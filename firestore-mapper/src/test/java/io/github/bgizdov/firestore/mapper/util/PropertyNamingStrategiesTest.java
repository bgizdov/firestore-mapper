package io.github.bgizdov.firestore.mapper.util;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class PropertyNamingStrategiesTest {

    @ParameterizedTest(name = "{0}: {1} -> {2}")
    @CsvSource(delimiter = '|', nullValues = "NULL", textBlock = """
            SNAKE_CASE       | fooBar   | foo_bar
            SNAKE_CASE       | FooBar   | foo_bar
            SNAKE_CASE       | URLValue | urlvalue
            SNAKE_CASE       | _x       | x
            SNAKE_CASE       | a_b      | a_b
            SNAKE_CASE       | NULL     | NULL
            KEBAB_CASE       | fooBar   | foo-bar
            KEBAB_CASE       | FooBar   | foo-bar
            KEBAB_CASE       | URLValue | url-value
            KEBAB_CASE       | plain    | plain
            KEBAB_CASE       | NULL     | NULL
            LOWER_DOT_CASE   | fooBar   | foo.bar
            LOWER_DOT_CASE   | URLValue | url.value
            LOWER_CASE       | FooBar   | foobar
            UPPER_CAMEL_CASE | fooBar   | FooBar
            UPPER_CAMEL_CASE | FooBar   | FooBar
            UPPER_CAMEL_CASE | x        | X
            UPPER_CAMEL_CASE | NULL     | NULL
            LOWER_CAMEL_CASE | FooBar   | FooBar
            NONE             | foo_Bar  | foo_Bar
            """)
    void translatesNames(final String strategy, final String input, final String expected) throws Exception {
        final PropertyNamingStrategy namingStrategy =
                (PropertyNamingStrategy) PropertyNamingStrategies.class.getField(strategy).get(null);

        assertThat(namingStrategy.translate(input)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0} keeps an empty name")
    @CsvSource({"SNAKE_CASE", "KEBAB_CASE", "LOWER_DOT_CASE", "LOWER_CASE", "UPPER_CAMEL_CASE", "LOWER_CAMEL_CASE", "NONE"})
    void keepsEmptyNames(final String strategy) throws Exception {
        final PropertyNamingStrategy namingStrategy =
                (PropertyNamingStrategy) PropertyNamingStrategies.class.getField(strategy).get(null);

        assertThat(namingStrategy.translate("")).isEmpty();
    }
}
