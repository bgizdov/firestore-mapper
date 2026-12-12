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

    /** Generates {@code com.example.Later} in its first round, like any other code generator would. */
    @SupportedAnnotationTypes("*")
    static final class LaterGenerator extends AbstractProcessor {
        private boolean done;

        @Override
        public SourceVersion getSupportedSourceVersion() {
            return SourceVersion.latestSupported();
        }

        @Override
        public boolean process(final Set<? extends TypeElement> annotations, final RoundEnvironment round) {
            if (!done) {
                done = true;
                try (Writer writer = processingEnv.getFiler().createSourceFile("com.example.Later").openWriter()) {
                    writer.write("package com.example;\npublic class Later {\n}\n");
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            }
            return false;
        }
    }

    @Test
    void fieldTypeGeneratedInALaterRoundWaitsForIt() {
        final InMemoryCompiler.Result result = InMemoryCompiler.create()
                .processor(new LaterGenerator())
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
