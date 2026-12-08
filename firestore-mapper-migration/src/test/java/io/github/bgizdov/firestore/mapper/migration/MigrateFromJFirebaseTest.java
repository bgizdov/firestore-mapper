package io.github.bgizdov.firestore.mapper.migration;

import static org.openrewrite.java.Assertions.java;
import static org.openrewrite.maven.Assertions.pomXml;

import java.nio.file.Path;
import java.nio.file.Paths;
import org.junit.jupiter.api.Test;
import org.openrewrite.InMemoryExecutionContext;
import org.openrewrite.java.JavaParser;
import org.openrewrite.maven.MavenExecutionContextView;
import org.openrewrite.maven.tree.MavenRepository;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

/**
 * Tests the declarative recipe in {@code META-INF/rewrite/migrate-from-jfirebase.yml}. The old jFirebase types no longer
 * exist anywhere, so they are supplied to the Java parser as stub sources under their old package names.
 */
class MigrateFromJFirebaseTest implements RewriteTest {

    private static final String RECIPE = "io.github.bgizdov.firestore.mapper.migration.MigrateFromJFirebase";

    private static final String[] OLD_TYPES = {
        "package in.kuros.jfirebase.entity; public @interface Entity { String value() default \"\"; }",
        "package in.kuros.jfirebase.entity; public @interface Id {}",
        "package in.kuros.jfirebase.entity; public interface DocumentTypeResolver {}",
        "package in.kuros.jfirebase.entity;"
            + " public @interface JFirebaseTypeResolver { Class<? extends DocumentTypeResolver> value(); }",
        "package in.kuros.jfirebase; public interface PersistenceService {}",
        "package in.kuros.jfirebase.provider.firebase; public class PersistenceServiceFactory {}",
        "package in.kuros.jfirebase.provider.firebase.query;"
            + " public class QueryBuilder { public static String collection() { return \"\"; } }",
        "package in.kuros.jfirebase.metadata; public class Attribute<T, V> {}",
        "package in.kuros.jfirebase.metadata; public class Metadata {}"
    };

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipeFromResource("/META-INF/rewrite/migrate-from-jfirebase.yml", RECIPE)
                .parser(JavaParser.fromJavaVersion().dependsOn(OLD_TYPES))
                .executionContext(localRepositoryContext());
    }

    /**
     * A tiny local Maven repository (src/test/resources/maven-repo) holding pom-only stubs of the old and new
     * coordinates, so the tests are hermetic: com.github.bgizdov:jFirebase is not on Maven Central (it came from
     * JitPack), and firestore-mapper:2.0.0 may not be published yet. It replaces ~/.m2 as the local repository.
     */
    private static final Path TEST_REPOSITORY = Paths.get("src/test/resources/maven-repo").toAbsolutePath();

    private static InMemoryExecutionContext localRepositoryContext() {
        InMemoryExecutionContext ctx = new InMemoryExecutionContext(Throwable::printStackTrace);
        MavenExecutionContextView.view(ctx).setLocalRepository(new MavenRepository(
                "local", TEST_REPOSITORY.toUri().toString(), "true", "true", true, null, null, null, false));
        return ctx;
    }

    @Test
    void rewritesEntityImports() {
        rewriteRun(java(
                """
                package com.acme;

                import in.kuros.jfirebase.entity.Entity;
                import in.kuros.jfirebase.entity.Id;

                @Entity("people")
                class Person {
                    @Id
                    String id;
                }
                """,
                """
                package com.acme;

                import io.github.bgizdov.firestore.mapper.entity.Entity;
                import io.github.bgizdov.firestore.mapper.entity.Id;

                @Entity("people")
                class Person {
                    @Id
                    String id;
                }
                """));
    }

    @Test
    void rewritesProviderPackage() {
        rewriteRun(java(
                """
                package com.acme;

                import in.kuros.jfirebase.provider.firebase.PersistenceServiceFactory;
                import in.kuros.jfirebase.provider.firebase.query.QueryBuilder;

                class Repo {
                    PersistenceServiceFactory factory;
                    QueryBuilder query;
                }
                """,
                """
                package com.acme;

                import io.github.bgizdov.firestore.mapper.provider.firestore.PersistenceServiceFactory;
                import io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder;

                class Repo {
                    PersistenceServiceFactory factory;
                    QueryBuilder query;
                }
                """));
    }

    @Test
    void renamesTypeResolverAnnotation() {
        rewriteRun(java(
                """
                package com.acme;

                import in.kuros.jfirebase.entity.DocumentTypeResolver;
                import in.kuros.jfirebase.entity.JFirebaseTypeResolver;

                @JFirebaseTypeResolver(Animal.Resolver.class)
                class Animal {
                    static class Resolver implements DocumentTypeResolver {}
                }
                """,
                """
                package com.acme;

                import io.github.bgizdov.firestore.mapper.entity.DocumentTypeResolver;
                import io.github.bgizdov.firestore.mapper.entity.TypeResolver;

                @TypeResolver(Animal.Resolver.class)
                class Animal {
                    static class Resolver implements DocumentTypeResolver {}
                }
                """));
    }

    @Test
    void rewritesMetadataClass() {
        rewriteRun(java(
                """
                package com.acme;

                import in.kuros.jfirebase.metadata.Attribute;
                import in.kuros.jfirebase.metadata.Metadata;

                public class Person_ extends Metadata {
                    public static Attribute<Person, String> id;
                    public static Attribute<Person, String> name;
                }
                class Person {}
                """,
                """
                package com.acme;

                import io.github.bgizdov.firestore.mapper.metadata.Attribute;
                import io.github.bgizdov.firestore.mapper.metadata.Metadata;

                public class Person_ extends Metadata {
                    public static Attribute<Person, String> id;
                    public static Attribute<Person, String> name;
                }
                class Person {}
                """));
    }

    @Test
    void rewritesJitPackDependency() {
        rewriteRun(pomXml(
                pom("com.github.bgizdov", "jFirebase", "1.6.0"),
                pom("io.github.bgizdov", "firestore-mapper", "2.0.0")));
    }

    @Test
    void rewritesOriginalDependency() {
        rewriteRun(pomXml(pom("in.kuros", "jFirebase", "1.0.3"), pom("io.github.bgizdov", "firestore-mapper", "2.0.0")));
    }

    @Test
    void rewritesVersionRange() {
        rewriteRun(pomXml(
                pom("com.github.bgizdov", "jFirebase", "[0.0, 2.0)"),
                pom("io.github.bgizdov", "firestore-mapper", "2.0.0")));
    }

    @Test
    void rewritesPropertyVersion() {
        rewriteRun(pomXml(
                """
                <project>
                    <modelVersion>4.0.0</modelVersion>
                    <groupId>com.acme</groupId>
                    <artifactId>app</artifactId>
                    <version>1.0.0</version>
                    <properties>
                        <jfirebase.version>1.6.0</jfirebase.version>
                    </properties>
                    <dependencies>
                        <dependency>
                            <groupId>com.github.bgizdov</groupId>
                            <artifactId>jFirebase</artifactId>
                            <version>${jfirebase.version}</version>
                        </dependency>
                    </dependencies>
                </project>
                """,
                """
                <project>
                    <modelVersion>4.0.0</modelVersion>
                    <groupId>com.acme</groupId>
                    <artifactId>app</artifactId>
                    <version>1.0.0</version>
                    <properties>
                        <jfirebase.version>2.0.0</jfirebase.version>
                    </properties>
                    <dependencies>
                        <dependency>
                            <groupId>io.github.bgizdov</groupId>
                            <artifactId>firestore-mapper</artifactId>
                            <version>${jfirebase.version}</version>
                        </dependency>
                    </dependencies>
                </project>
                """));
    }

    @Test
    void rewritesManagedDependency() {
        rewriteRun(pomXml(
                """
                <project>
                    <modelVersion>4.0.0</modelVersion>
                    <groupId>com.acme</groupId>
                    <artifactId>app</artifactId>
                    <version>1.0.0</version>
                    <dependencyManagement>
                        <dependencies>
                            <dependency>
                                <groupId>com.github.bgizdov</groupId>
                                <artifactId>jFirebase</artifactId>
                                <version>1.6.0</version>
                            </dependency>
                        </dependencies>
                    </dependencyManagement>
                    <dependencies>
                        <dependency>
                            <groupId>com.github.bgizdov</groupId>
                            <artifactId>jFirebase</artifactId>
                        </dependency>
                    </dependencies>
                </project>
                """,
                """
                <project>
                    <modelVersion>4.0.0</modelVersion>
                    <groupId>com.acme</groupId>
                    <artifactId>app</artifactId>
                    <version>1.0.0</version>
                    <dependencyManagement>
                        <dependencies>
                            <dependency>
                                <groupId>io.github.bgizdov</groupId>
                                <artifactId>firestore-mapper</artifactId>
                                <version>2.0.0</version>
                            </dependency>
                        </dependencies>
                    </dependencyManagement>
                    <dependencies>
                        <dependency>
                            <groupId>io.github.bgizdov</groupId>
                            <artifactId>firestore-mapper</artifactId>
                        </dependency>
                    </dependencies>
                </project>
                """));
    }

    @Test
    void leavesJitPackRepositoryInPlace() {
        rewriteRun(pomXml(
                """
                <project>
                    <modelVersion>4.0.0</modelVersion>
                    <groupId>com.acme</groupId>
                    <artifactId>app</artifactId>
                    <version>1.0.0</version>
                    <repositories>
                        <repository>
                            <id>jitpack.io</id>
                            <url>https://jitpack.io</url>
                        </repository>
                    </repositories>
                    <dependencies>
                        <dependency>
                            <groupId>com.github.bgizdov</groupId>
                            <artifactId>jFirebase</artifactId>
                            <version>1.6.0</version>
                        </dependency>
                    </dependencies>
                </project>
                """,
                """
                <project>
                    <modelVersion>4.0.0</modelVersion>
                    <groupId>com.acme</groupId>
                    <artifactId>app</artifactId>
                    <version>1.0.0</version>
                    <repositories>
                        <repository>
                            <id>jitpack.io</id>
                            <url>https://jitpack.io</url>
                        </repository>
                    </repositories>
                    <dependencies>
                        <dependency>
                            <groupId>io.github.bgizdov</groupId>
                            <artifactId>firestore-mapper</artifactId>
                            <version>2.0.0</version>
                        </dependency>
                    </dependencies>
                </project>
                """));
    }

    @Test
    void leavesUnrelatedCodeAlone() {
        rewriteRun(java(
                """
                package com.acme;

                import java.util.List;

                class Unrelated {
                    List<String> names;
                }
                """));
    }

    /** The renamed annotation's import is appended after the existing imports: valid Java, only the order differs. */
    @Test
    void rewritesMixedImportsInOneFile() {
        rewriteRun(java(
                """
                package com.acme;

                import static in.kuros.jfirebase.provider.firebase.query.QueryBuilder.collection;

                import in.kuros.jfirebase.entity.DocumentTypeResolver;
                import in.kuros.jfirebase.entity.Entity;
                import in.kuros.jfirebase.entity.JFirebaseTypeResolver;
                import in.kuros.jfirebase.metadata.*;
                import in.kuros.jfirebase.provider.firebase.PersistenceServiceFactory;

                @Entity("animals")
                @JFirebaseTypeResolver(Animal.Resolver.class)
                class Animal {
                    static class Resolver implements DocumentTypeResolver {}

                    PersistenceServiceFactory factory;
                    Attribute<Animal, String> name;
                    Metadata metadata;
                    String path = collection();
                }
                """,
                """
                package com.acme;

                import static io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder.collection;

                import io.github.bgizdov.firestore.mapper.entity.DocumentTypeResolver;
                import io.github.bgizdov.firestore.mapper.entity.Entity;
                import io.github.bgizdov.firestore.mapper.metadata.*;
                import io.github.bgizdov.firestore.mapper.provider.firestore.PersistenceServiceFactory;
                import io.github.bgizdov.firestore.mapper.entity.TypeResolver;

                @Entity("animals")
                @TypeResolver(Animal.Resolver.class)
                class Animal {
                    static class Resolver implements DocumentTypeResolver {}

                    PersistenceServiceFactory factory;
                    Attribute<Animal, String> name;
                    Metadata metadata;
                    String path = collection();
                }
                """));
    }

    private static String pom(String groupId, String artifactId, String version) {
        return """
                <project>
                    <modelVersion>4.0.0</modelVersion>
                    <groupId>com.acme</groupId>
                    <artifactId>app</artifactId>
                    <version>1.0.0</version>
                    <dependencies>
                        <dependency>
                            <groupId>%s</groupId>
                            <artifactId>%s</artifactId>
                            <version>%s</version>
                        </dependency>
                    </dependencies>
                </project>
                """.formatted(groupId, artifactId, version);
    }
}
