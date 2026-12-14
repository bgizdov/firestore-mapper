package io.github.bgizdov.firestore.mapper.processor;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import javax.tools.Diagnostic;
import javax.tools.JavaFileObject;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/** One test per check: the diagnostic kind, its message, and the line of the element it points at. */
class ChecksTest {

    private static final String IMPORTS = """
            package com.example;

            import io.github.bgizdov.firestore.mapper.convert.Convert;
            import io.github.bgizdov.firestore.mapper.entity.CreateTime;
            import io.github.bgizdov.firestore.mapper.entity.Entity;
            import io.github.bgizdov.firestore.mapper.entity.Id;
            import io.github.bgizdov.firestore.mapper.entity.IdReference;
            import io.github.bgizdov.firestore.mapper.entity.Parent;
            import io.github.bgizdov.firestore.mapper.entity.Transient;
            import io.github.bgizdov.firestore.mapper.entity.UpdateTime;
            import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.Attributes;
            import io.github.bgizdov.firestore.mapper.metadata.Metadata;

            import java.util.Collection;
            import java.util.List;
            import java.util.Map;
            import java.util.Set;

            """;

    private static InMemoryCompiler.Result compile(final String name, final String body) {
        return InMemoryCompiler.create()
                .source("com.example.Person", GenerationTest.PERSON)
                .source("com.example." + name, IMPORTS + body)
                .compile();
    }

    /** Asserts exactly one diagnostic of the kind, with the message, on the line of {@code body} holding {@code at}. */
    private static void assertOnly(final InMemoryCompiler.Result result, final Diagnostic.Kind kind, final String message,
                                   final String body, final String at) {
        final List<Diagnostic<? extends JavaFileObject>> found = result.diagnostics(kind);
        assertThat(found).as(result.toString()).hasSize(1);
        assertThat(found.get(0).getMessage(Locale.ROOT)).isEqualTo(message);
        assertThat(found.get(0).getLineNumber()).as("line of " + at).isEqualTo(lineOf(IMPORTS + body, at));
    }

    private static long lineOf(final String source, final String text) {
        final String[] lines = source.split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            if (lines[i].contains(text)) {
                return i + 1;
            }
        }
        throw new AssertionError(text + " not found");
    }

    @Test
    void entityOnARecordIsAccepted() {
        final String body = """
                @Entity("rec")
                public record Rec(@Id String id, @Parent(Person.class) String personId, @CreateTime java.util.Date created) {
                }
                """;
        final InMemoryCompiler.Result result = compile("Rec", body);

        assertThat(result.success()).as(result.toString()).isTrue();
        assertThat(result.diagnostics()).as(result.toString()).isEmpty();
        assertThat(result.generatedSources()).containsOnlyKeys("com.example.Person_", "com.example.Rec_");
    }

    @Test
    void entityChecksApplyToARecord() {
        final String body = """
                @Entity("rec")
                public record Rec(@Id String a, @Id String b, @Parent String parentId) {
                }
                """;
        final InMemoryCompiler.Result result = compile("Rec", body);

        assertThat(result.success()).isFalse();
        assertThat(result.messages(Diagnostic.Kind.ERROR)).containsExactlyInAnyOrder(
                "Multiple @Id mapping found or class: com.example.Rec",
                "Parent is missing either value/collection for field: parentId");
    }

    @Test
    void aRecordWithoutAnIdIsAnError() {
        final String body = """
                @Entity("rec")
                public record Rec(String name) {
                }
                """;
        final InMemoryCompiler.Result result = compile("Rec", body);

        assertOnly(result, Diagnostic.Kind.ERROR, "@Id not found for class: class com.example.Rec", body, "public record Rec");
    }

    @Test
    void entityOnAnInterfaceIsAnError() {
        final String body = """
                @Entity("iface")
                public interface Iface {
                }
                """;
        final InMemoryCompiler.Result result = compile("Iface", body);

        assertOnly(result, Diagnostic.Kind.ERROR,
                "Class com.example.Iface is annotated with @Entity: an entity must be a class, not an interface", body, "public interface Iface");
    }

    @Test
    void entityOnAnEnumIsAnError() {
        final String body = """
                @Entity("kind")
                public enum Kind {
                    A
                }
                """;
        final InMemoryCompiler.Result result = compile("Kind", body);

        assertOnly(result, Diagnostic.Kind.ERROR,
                "Class com.example.Kind is annotated with @Entity: an entity must be a class, not an enum", body, "public enum Kind");
    }

    @Test
    void missingIdIsAnError() {
        final String body = """
                @Entity("noid")
                public class NoId {
                    private String name;
                }
                """;
        final InMemoryCompiler.Result result = compile("NoId", body);

        assertThat(result.success()).isFalse();
        assertOnly(result, Diagnostic.Kind.ERROR, "@Id not found for class: class com.example.NoId", body, "public class NoId");
    }

    @Test
    void idOnASuperclassIsFound() {
        final InMemoryCompiler.Result result = InMemoryCompiler.create()
                .source("com.example.Base", IMPORTS + """
                        public class Base {
                            @Id private String id;
                        }
                        """)
                .source("com.example.Sub", IMPORTS + """
                        @Entity("sub")
                        public class Sub extends Base {
                            private String name;
                        }
                        """)
                .compile();

        assertThat(result.success()).as(result.toString()).isTrue();
        assertThat(result.diagnostics()).isEmpty();
    }

    @Test
    void aFieldShadowingAnInheritedMarkedFieldCountsOnce() {
        final InMemoryCompiler.Result result = InMemoryCompiler.create()
                .source("com.example.BaseDoc", IMPORTS + """
                        public abstract class BaseDoc {
                            @Id protected String id;
                            @UpdateTime protected java.util.Date modified;
                        }
                        """)
                .source("com.example.Shadow", IMPORTS + """
                        @Entity("shadow")
                        public class Shadow extends BaseDoc {
                            @Id private String id;
                            @UpdateTime private java.util.Date modified;
                        }
                        """)
                .compile();

        assertThat(result.success()).as(result.toString()).isTrue();
        assertThat(result.diagnostics()).isEmpty();
    }

    @Test
    void anIdShadowedByAnUnmarkedFieldIsNotFound() {
        final String body = """
                @Entity("hidden")
                public class HiddenId extends BaseDoc {
                    private String id;
                }
                """;
        final InMemoryCompiler.Result result = InMemoryCompiler.create()
                .source("com.example.BaseDoc", IMPORTS + "public abstract class BaseDoc {\n    @Id protected String id;\n}\n")
                .source("com.example.HiddenId", IMPORTS + body)
                .compile();

        assertOnly(result, Diagnostic.Kind.ERROR, "@Id not found for class: class com.example.HiddenId", body, "public class HiddenId");
    }

    @Test
    void selfReferentialCollectionTypesAreChecked() {
        final InMemoryCompiler.Result result = compile("Tree", """
                @Entity("tree")
                public class Tree {
                    @Id private String id;
                    private Node root;
                    private Chain chain;
                    private Bad bad;

                    public static class Node extends java.util.HashMap<String, Node> {
                    }

                    public static class Chain extends java.util.ArrayList<Chain> {
                    }

                    public static class Bad extends java.util.HashMap<String, Set<Bad>> {
                    }
                }
                """);

        assertThat(result.success()).as(result.toString()).isTrue();
        assertThat(result.messages(Diagnostic.Kind.WARNING))
                .containsExactly("Serializing Collections is not supported, please use Lists instead");
    }

    @ParameterizedTest
    @ValueSource(strings = {"Id", "CreateTime", "UpdateTime"})
    void twoFieldsWithTheSameMarkerAreAnError(final String annotation) {
        final String body = """
                @Entity("twice")
                public class Twice {
                    @Id private String key;
                    @%1$s private java.util.Date first;
                    @%1$s private java.util.Date second;
                }
                """.formatted(annotation);
        final InMemoryCompiler.Result result = compile("Twice", body);

        assertThat(result.success()).isFalse();
        assertOnly(result, Diagnostic.Kind.ERROR, "Multiple @" + annotation + " mapping found or class: com.example.Twice",
                body, "second;");
    }

    @Test
    void twoParentsAreAnError() {
        final String body = """
                @Entity("twice")
                public class TwoParents {
                    @Id private String key;
                    @Parent(Person.class) private String first;
                    @Parent(collection = "people") private String second;
                }
                """;
        final InMemoryCompiler.Result result = compile("TwoParents", body);

        assertOnly(result, Diagnostic.Kind.ERROR, "Multiple @Parent mapping found or class: com.example.TwoParents",
                body, "String second;");
    }

    @Test
    void aSecondIdInheritedFromASuperclassIsReportedOnTheEntityField() {
        final String body = """
                @Entity("sub")
                public class SubWithId extends BaseWithId {
                    @Id private String ownId;
                }
                """;
        final InMemoryCompiler.Result result = InMemoryCompiler.create()
                .source("com.example.BaseWithId", IMPORTS + "public class BaseWithId {\n    @Id private String id;\n}\n")
                .source("com.example.SubWithId", IMPORTS + body)
                .compile();

        assertOnly(result, Diagnostic.Kind.ERROR, "Multiple @Id mapping found or class: com.example.SubWithId", body, "ownId;");
    }

    @Test
    void twoIdsOnlyInTheSuperclassAreReportedOnTheEntity() {
        final String body = """
                @Entity("sub")
                public class SubOfTwo extends BaseWithTwo {
                    private String name;
                }
                """;
        final InMemoryCompiler.Result result = InMemoryCompiler.create()
                .source("com.example.BaseWithTwo", IMPORTS + "public class BaseWithTwo {\n    @Id private String a;\n    @Id private String b;\n}\n")
                .source("com.example.SubOfTwo", IMPORTS + body)
                .compile();

        assertOnly(result, Diagnostic.Kind.ERROR, "Multiple @Id mapping found or class: com.example.SubOfTwo", body, "public class SubOfTwo");
    }

    @ParameterizedTest
    @ValueSource(strings = {"@Parent", "@Parent()", "@IdReference", "@IdReference(collection = \"\")",
            "@Parent(value = IdReference.DEFAULT.class)"})
    void parentOrIdReferenceWithoutTargetIsAnError(final String annotation) {
        final String body = """
                @Entity("child")
                public class Child {
                    @Id private String id;
                    %s
                    private String personId;
                }
                """.formatted(annotation);
        final InMemoryCompiler.Result result = compile("Child", body);

        assertThat(result.success()).isFalse();
        assertOnly(result, Diagnostic.Kind.ERROR, "Parent is missing either value/collection for field: personId", body, "personId;");
    }

    @Test
    void parentThatIsNotAnEntityIsAnError() {
        final String body = """
                @Entity("child")
                public class Orphan {
                    @Id private String id;
                    @Parent(Plain.class) private String plainId;
                    @IdReference(value = Plain.class, collection = "plain") private String otherId;
                    @Parent(collection = "people") @IdReference(Person.class) private String ok;
                    public static class Plain {
                    }
                }
                """;
        final InMemoryCompiler.Result result = compile("Orphan", body);

        assertThat(result.success()).isFalse();
        final List<Diagnostic<? extends JavaFileObject>> errors = result.diagnostics(Diagnostic.Kind.ERROR);
        assertThat(errors).extracting(d -> d.getMessage(Locale.ROOT)).containsExactly(
                "Multiple @Parent mapping found or class: com.example.Orphan",
                "@Parent on field plainId names com.example.Orphan.Plain, which is not an @Entity",
                "@IdReference on field otherId names com.example.Orphan.Plain, which is not an @Entity");
        assertThat(errors.get(1).getLineNumber()).isEqualTo(lineOf(IMPORTS + body, "plainId;"));
        assertThat(errors.get(2).getLineNumber()).isEqualTo(lineOf(IMPORTS + body, "otherId;"));
    }

    @Test
    void parentByCollectionOrEntityIsAccepted() {
        final String body = """
                @Entity("child")
                public class GoodChild {
                    @Id private String id;
                    @Parent(Person.class) private String personId;
                    @IdReference(collection = "things") private String thingId;
                }
                """;
        final InMemoryCompiler.Result result = compile("GoodChild", body);

        assertThat(result.success()).as(result.toString()).isTrue();
        assertThat(result.diagnostics()).isEmpty();
    }

    @Test
    void typesTheMapperRefusesAreWarnings() {
        final String body = """
                @Entity("odd")
                public class Odd {
                    @Id private String id;
                    private char initial;
                    private Character grade;
                    private String[] names;
                    private Set<String> tags;
                    private Map<Integer, String> byNumber;
                    private List<char[]> chunks;
                    private Map<String, Set<String>> groups;
                    private Collection<String> anyCollection;
                    private List<String> list;
                    private Map<String, String> map;
                    private transient char skippedTransient;
                    @Transient private Set<String> skippedAnnotated;
                    @Convert(SetConverter.class) private Set<String> skippedConverted;
                    private static char skippedStatic;
                }
                """;
        final InMemoryCompiler.Result result = InMemoryCompiler.create()
                .source("com.example.SetConverter", """
                        package com.example;

                        import io.github.bgizdov.firestore.mapper.convert.Converter;

                        import java.util.List;
                        import java.util.Set;

                        public class SetConverter implements Converter<Set<String>, List<String>> {
                            public List<String> toStored(Set<String> value) {
                                return List.copyOf(value);
                            }

                            public Set<String> fromStored(List<String> value) {
                                return Set.copyOf(value);
                            }
                        }
                        """)
                .source("com.example.Odd", IMPORTS + body)
                .compile();

        assertThat(result.success()).as(result.toString()).isTrue();
        final List<Diagnostic<? extends JavaFileObject>> warnings = result.diagnostics(Diagnostic.Kind.WARNING);
        assertThat(warnings).extracting(d -> d.getMessage(Locale.ROOT)).containsExactly(
                "Characters are not supported, please use Strings",
                "Characters are not supported, please use Strings",
                "Serializing Arrays is not supported, please use Lists instead",
                "Serializing Collections is not supported, please use Lists instead",
                "Maps with non-string keys are not supported",
                "Serializing Arrays is not supported, please use Lists instead",
                "Serializing Collections is not supported, please use Lists instead");
        assertThat(warnings).extracting(Diagnostic::getLineNumber).containsExactly(
                lineOf(IMPORTS + body, "initial;"),
                lineOf(IMPORTS + body, "grade;"),
                lineOf(IMPORTS + body, "names;"),
                lineOf(IMPORTS + body, "tags;"),
                lineOf(IMPORTS + body, "byNumber;"),
                lineOf(IMPORTS + body, "chunks;"),
                lineOf(IMPORTS + body, "groups;"));
    }

    @Test
    void typesTheMapperRefusesOnARecordAreErrors() {
        final String body = """
                @Entity("odd")
                public record OddRecord(
                        @Id String id,
                        char initial,
                        String[] names,
                        Set<String> tags,
                        Map<Integer, String> byNumber,
                        List<String> list,
                        @Transient Set<String> skippedAnnotated,
                        @Convert(SetConverter.class) Set<String> skippedConverted) {
                    private static char skippedStatic;
                }
                """;
        final InMemoryCompiler.Result result = InMemoryCompiler.create()
                .source("com.example.SetConverter", """
                        package com.example;

                        import io.github.bgizdov.firestore.mapper.convert.Converter;

                        import java.util.List;
                        import java.util.Set;

                        public class SetConverter implements Converter<Set<String>, List<String>> {
                            public List<String> toStored(Set<String> value) {
                                return List.copyOf(value);
                            }

                            public Set<String> fromStored(List<String> value) {
                                return Set.copyOf(value);
                            }
                        }
                        """)
                .source("com.example.OddRecord", IMPORTS + body)
                .compile();

        assertThat(result.success()).isFalse();
        assertThat(result.diagnostics(Diagnostic.Kind.WARNING)).as(result.toString()).isEmpty();
        final List<Diagnostic<? extends JavaFileObject>> errors = result.diagnostics(Diagnostic.Kind.ERROR);
        assertThat(errors).extracting(d -> d.getMessage(Locale.ROOT)).containsExactly(
                "Characters are not supported, please use Strings",
                "Serializing Arrays is not supported, please use Lists instead",
                "Serializing Collections is not supported, please use Lists instead",
                "Maps with non-string keys are not supported");
        assertThat(errors).extracting(Diagnostic::getLineNumber).containsExactly(
                lineOf(IMPORTS + body, "initial,"),
                lineOf(IMPORTS + body, "names,"),
                lineOf(IMPORTS + body, "tags,"),
                lineOf(IMPORTS + body, "byNumber,"));
    }

    @Test
    void handWrittenMetadataFieldNotOnTheEntityIsAnError() {
        final String body = """
                @Metadata(Person.class)
                public class People_ {
                    public static final Attribute<Person, String> personId = Attributes.attribute(Person.class, "personId");
                    public static final Attribute<Person, String> missing = Attributes.attribute(Person.class, "missing");
                }
                """;
        final InMemoryCompiler.Result result = compile("People_", body);

        assertThat(result.success()).as(result.toString()).isFalse();
        assertOnly(result, Diagnostic.Kind.ERROR, "field not mapped correctly: missing, class: com.example.People_", body, "missing =");
    }

    @Test
    void handWrittenMetadataFieldNamedAfterAnEntityFieldThatIsNotAnAttributeIsAnError() {
        final String body = """
                @Metadata(Person.class)
                public class People_ {
                    public static final String personId = "personId";
                }
                """;
        final InMemoryCompiler.Result result = compile("People_", body);

        assertThat(result.success()).as(result.toString()).isFalse();
        assertOnly(result, Diagnostic.Kind.ERROR, "field should be of type Attribute: personId, class: com.example.People_",
                body, "personId =");
    }

    @Test
    void handWrittenMetadataMayHoldHelperConstants() {
        final String body = """
                @Metadata(Person.class)
                public class People_ {
                    public static final String COLLECTION = "people";
                    private static final int PAGE_SIZE = 20;
                    public static final Attribute<Person, String> personId = Attributes.attribute(Person.class, "personId");
                }
                """;
        final InMemoryCompiler.Result result = compile("People_", body);

        assertThat(result.success()).as(result.toString()).isTrue();
        assertThat(result.diagnostics()).isEmpty();
    }

    @Test
    void handWrittenMetadataWithANonFinalStaticAttributeIsAWarning() {
        final String body = """
                @Metadata(Person.class)
                public class People_ {
                    public static volatile Attribute<Person, String> personId;
                }
                """;
        final InMemoryCompiler.Result result = compile("People_", body);

        assertThat(result.success()).as(result.toString()).isTrue();
        assertOnly(result, Diagnostic.Kind.WARNING,
                "static Attribute field is not final: personId, class: com.example.People_;"
                        + " hand-written metadata classes are no longer filled by a package scan,"
                        + " declare it public static final and initialise it with Attributes.attribute (see docs/entities.md)",
                body, "personId;");
    }

    @Test
    void handWrittenMetadataForARecordHasNoDiagnostic() {
        final String body = """
                @Metadata(Point.class)
                public class Point_ {
                    public static final Attribute<Point, Integer> x = Attributes.attribute(Point.class, "x");
                }
                """;
        final InMemoryCompiler.Result result = InMemoryCompiler.create()
                .source("com.example.Point", "package com.example;\npublic record Point(int x) {\n}\n")
                .source("com.example.Point_", IMPORTS + body)
                .compile();

        assertThat(result.success()).as(result.toString()).isTrue();
        assertThat(result.diagnostics()).isEmpty();
    }

    @Test
    void correctHandWrittenMetadataHasNoWarning() {
        final String body = """
                @Metadata(Person.class)
                public class People_ {
                    public static final Attribute<Person, String> personId = Attributes.attribute(Person.class, "personId");
                }
                """;
        final InMemoryCompiler.Result result = compile("People_", body);

        assertThat(result.success()).as(result.toString()).isTrue();
        assertThat(result.diagnostics()).isEmpty();
    }
}
