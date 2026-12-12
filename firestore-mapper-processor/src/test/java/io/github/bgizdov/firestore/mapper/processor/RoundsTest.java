package io.github.bgizdov.firestore.mapper.processor;

import org.junit.jupiter.api.Test;

import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.RoundEnvironment;
import javax.annotation.processing.SupportedAnnotationTypes;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.TypeElement;
import javax.tools.Diagnostic;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Field types that do not exist yet when the entity is processed. */
class RoundsTest {

    private static final String HOLDER = """
            package com.example;

            import io.github.bgizdov.firestore.mapper.entity.Entity;
            import io.github.bgizdov.firestore.mapper.entity.Id;

            @Entity("holder")
            public class Holder {
                @Id private String id;
                private Later later;
            }
            """;

    /** Generates one source in its first round. */
    @SupportedAnnotationTypes("*")
    static final class SourceGenerator extends AbstractProcessor {
        private final String name;
        private final String text;
        private boolean done;

        SourceGenerator(final String name, final String text) {
            this.name = name;
            this.text = text;
        }

        @Override
        public SourceVersion getSupportedSourceVersion() {
            return SourceVersion.latestSupported();
        }

        @Override
        public boolean process(final Set<? extends TypeElement> annotations, final RoundEnvironment round) {
            if (!done) {
                done = true;
                try (Writer writer = processingEnv.getFiler().createSourceFile(name).openWriter()) {
                    writer.write(text);
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            }
            return false;
        }
    }

    private static final String ENTITY_IMPORTS = """
            package com.example;

            import io.github.bgizdov.firestore.mapper.entity.Entity;
            import io.github.bgizdov.firestore.mapper.entity.Id;
            import io.github.bgizdov.firestore.mapper.entity.IdReference;
            import io.github.bgizdov.firestore.mapper.entity.Parent;

            """;

    @Test
    void superclassGeneratedInALaterRoundIsCheckedOnceItExists() {
        final InMemoryCompiler.Result result = InMemoryCompiler.create()
                .processor(new SourceGenerator("com.example.Base", ENTITY_IMPORTS + """
                        public class Base {
                            @Id protected String id;
                        }
                        """))
                .source("com.example.Emp", ENTITY_IMPORTS + """
                        @Entity("emps")
                        public class Emp extends Base {
                            private int salary;
                        }
                        """)
                .compile();

        assertThat(result.success()).as(result.toString()).isTrue();
        assertThat(result.diagnostics()).isEmpty();
        assertThat(result.generated("com.example.Emp_")).contains("public static volatile Attribute<Emp, Integer> salary;\n");
    }

    @Test
    void parentGeneratedInALaterRoundIsCheckedOnceItExists() {
        final InMemoryCompiler.Result result = InMemoryCompiler.create()
                .processor(new SourceGenerator("com.example.Owner", ENTITY_IMPORTS + """
                        @Entity("owners")
                        public class Owner {
                            @Id private String id;
                        }
                        """))
                .source("com.example.Pet", ENTITY_IMPORTS + """
                        @Entity("pets")
                        public class Pet {
                            @Id private String id;
                            @Parent(Owner.class) private String ownerId;
                        }
                        """)
                .compile();

        assertThat(result.success()).as(result.toString()).isTrue();
        assertThat(result.diagnostics()).isEmpty();
        assertThat(result.generatedSources()).containsKeys("com.example.Pet_", "com.example.Owner_");
    }

    @Test
    void referenceGeneratedInALaterRoundThatIsNotAnEntityIsReported() {
        final InMemoryCompiler.Result result = InMemoryCompiler.create()
                .processor(new SourceGenerator("com.example.Plain", "package com.example;\npublic class Plain {\n}\n"))
                .source("com.example.Pet", ENTITY_IMPORTS + """
                        @Entity("pets")
                        public class Pet {
                            @Id private String id;
                            @IdReference(Plain.class) private String plainId;
                        }
                        """)
                .compile();

        assertThat(result.success()).isFalse();
        assertThat(result.messages(Diagnostic.Kind.ERROR))
                .containsExactly("@IdReference on field plainId names com.example.Plain, which is not an @Entity");
    }

    @Test
    void referenceToAMissingClassLeavesTheErrorToTheCompiler() {
        final InMemoryCompiler.Result result = InMemoryCompiler.create()
                .source("com.example.Pet", ENTITY_IMPORTS + """
                        @Entity("pets")
                        public class Pet {
                            @Id private String id;
                            @Parent(Missing.class) private String missingId;
                        }
                        """)
                .compile();

        assertThat(result.success()).isFalse();
        assertThat(result.messages(Diagnostic.Kind.ERROR)).singleElement().asString().contains("cannot find symbol");
    }

    @Test
    void fieldTypeGeneratedInALaterRoundWaitsForIt() {
        final InMemoryCompiler.Result result = InMemoryCompiler.create()
                .processor(new SourceGenerator("com.example.Later", "package com.example;\npublic class Later {\n}\n"))
                .source("com.example.Holder", HOLDER)
                .compile();

        assertThat(result.success()).as(result.toString()).isTrue();
        assertThat(result.diagnostics()).isEmpty();
        assertThat(result.generated("com.example.Holder_")).contains("public static volatile Attribute<Holder, Later> later;\n");
    }

    @Test
    void fieldTypeThatNeverExistsIsReported() {
        final InMemoryCompiler.Result result = InMemoryCompiler.create()
                .source("com.example.Holder", HOLDER)
                .compile();

        assertThat(result.success()).isFalse();
        assertThat(result.messages(Diagnostic.Kind.WARNING))
                .containsExactly("Not generating com.example.Holder_: the field type Later could not be resolved");
        assertThat(result.generatedSources()).isEmpty();
    }
}
