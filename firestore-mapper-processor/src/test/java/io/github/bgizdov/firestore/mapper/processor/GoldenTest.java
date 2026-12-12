package io.github.bgizdov.firestore.mapper.processor;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Compiles the examples module's {@code Employee} and {@code Account} (read from that module's sources, so the test
 * follows them) and checks the generated classes declare the same attributes as the hand-written
 * {@code Employee_} and {@code Account_} next to them: names, {@code Attribute} or {@code MapAttribute}, and type
 * arguments.
 */
class GoldenTest {

    private static final String PACKAGE = "io.github.bgizdov.firestore.mapper.examples.entity";
    private static final List<String> ENTITIES = List.of("Person", "Employee", "Account");

    @ParameterizedTest
    @ValueSource(strings = {"Employee_", "Account_"})
    void generatedAttributesMatchTheHandWrittenOnes(final String metadataClass) throws Exception {
        final InMemoryCompiler generated = compiler();
        final InMemoryCompiler handWritten = compiler().withoutProcessor();
        for (String entity : ENTITIES) {
            generated.source(PACKAGE + "." + entity, example(entity));
            handWritten.source(PACKAGE + "." + entity, example(entity));
        }
        handWritten.source(PACKAGE + "." + metadataClass, example(metadataClass));

        final InMemoryCompiler.Result generatedResult = generated.compile();
        final InMemoryCompiler.Result handWrittenResult = handWritten.compile();

        assertThat(generatedResult.success()).as(generatedResult.toString()).isTrue();
        assertThat(handWrittenResult.success()).as(handWrittenResult.toString()).isTrue();
        final List<String> expected = attributes(handWrittenResult.classLoader().loadClass(PACKAGE + "." + metadataClass));
        assertThat(expected).isNotEmpty();
        assertThat(attributes(generatedResult.classLoader().loadClass(PACKAGE + "." + metadataClass))).isEqualTo(expected);
    }

    private static InMemoryCompiler compiler() {
        return InMemoryCompiler.create().classpathOf(lombok.Data.class);
    }

    /** Each attribute field as "name: generic type", in declaration order. */
    private static List<String> attributes(final Class<?> metadata) {
        return Arrays.stream(metadata.getDeclaredFields())
                .filter(f -> !f.isSynthetic() && Modifier.isStatic(f.getModifiers()))
                .map(GoldenTest::describe)
                .collect(Collectors.toList());
    }

    private static String describe(final Field field) {
        return field.getName() + ": " + field.getGenericType().getTypeName();
    }

    private static String example(final String simpleName) throws IOException {
        return Files.readString(examplesSources().resolve(PACKAGE.replace('.', '/')).resolve(simpleName + ".java"));
    }

    private static Path examplesSources() {
        Path dir = Paths.get("").toAbsolutePath();
        while (dir != null) {
            final Path candidate = dir.resolve("firestore-mapper-examples/src/main/java");
            if (Files.isDirectory(candidate)) {
                return candidate;
            }
            dir = dir.getParent();
        }
        throw new IllegalStateException("firestore-mapper-examples not found from " + Paths.get("").toAbsolutePath());
    }
}
