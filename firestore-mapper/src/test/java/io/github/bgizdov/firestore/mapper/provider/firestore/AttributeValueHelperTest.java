package io.github.bgizdov.firestore.mapper.provider.firestore;

import static org.junit.jupiter.api.Assertions.assertIterableEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.cloud.firestore.FieldPath;
import com.google.common.collect.Lists;
import io.github.bgizdov.firestore.mapper.entity.SnakeCaseClass;
import io.github.bgizdov.firestore.mapper.entity.SnakeCaseClass_;
import io.github.bgizdov.firestore.mapper.entity.TemporalClass;
import io.github.bgizdov.firestore.mapper.entity.TemporalClass_;
import io.github.bgizdov.firestore.mapper.entity.TestClass;
import io.github.bgizdov.firestore.mapper.entity.TestClass_;
import io.github.bgizdov.firestore.mapper.it.entity.Money;
import io.github.bgizdov.firestore.mapper.it.entity.Product;
import io.github.bgizdov.firestore.mapper.it.entity.Note;
import io.github.bgizdov.firestore.mapper.it.entity.Note_;
import io.github.bgizdov.firestore.mapper.it.entity.Product_;
import io.github.bgizdov.firestore.mapper.it.entity.VersionedNote;
import io.github.bgizdov.firestore.mapper.it.entity.VersionedNote_;
import io.github.bgizdov.firestore.mapper.metadata.AttributeValue;
import io.github.bgizdov.firestore.mapper.metadata.ValuePath;
import io.github.bgizdov.firestore.mapper.util.PropertyNamingStrategies;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Date;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.apache.commons.lang3.RandomStringUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AttributeValueHelperTest {

    private AttributeValueHelper attributeValueHelper;
    /** A helper of a service configured with SNAKE_CASE. */
    private AttributeValueHelper snake;

    @BeforeEach
    void setUp() {
        attributeValueHelper = new AttributeValueHelper(PropertyNamingStrategies.NONE);
        snake = new AttributeValueHelper(PropertyNamingStrategies.SNAKE_CASE);
    }

    @Test
    void shouldCreateFieldPathForAttributeValues() {
        final String id = RandomStringUtils.randomAlphanumeric(3);
        final String value = RandomStringUtils.randomAlphanumeric(5);
        final String mapKey = RandomStringUtils.randomAlphanumeric(4);
        final String mapValue = RandomStringUtils.randomAlphanumeric(4);
        final List<AttributeValue<TestClass, ?>> attributeValues = AttributeValue
                .with(TestClass_.testId, id)
                .with(TestClass_.testValue, value)
                .with(TestClass_.testMap, mapKey, mapValue)
                .build();

        final List<FieldPath> fieldPaths = attributeValueHelper.getFieldPaths(attributeValues);

        final ArrayList<FieldPath> expected = Lists.newArrayList(FieldPath.of("testId"), FieldPath.of("testValue"), FieldPath.of("testMap", mapKey));
        assertIterableEquals(expected, fieldPaths);
    }

    @Test
    void shouldAddValuePathsToMap() {
        final Map<String, Object> map = new HashMap<>();
        map.put("xyz", "lkasd");

        attributeValueHelper.addValuePaths(map, Lists.newArrayList(ValuePath.of(1, "a", "b", "c"), ValuePath.of(1, "a", "x", "d")));
    }

    @Test
    void shouldKeepJavaNamesInFieldPathsWithoutStrategy() {
        final List<AttributeValue<TestClass, ?>> values = AttributeValue.with(TestClass_.testValue, "v").build();

        assertIterableEquals(Lists.newArrayList(FieldPath.of("testValue")), attributeValueHelper.getFieldPaths(values));
    }

    @Test
    void shouldTranslateFieldPathsWithTheHelpersStrategy() {
        final List<AttributeValue<SnakeCaseClass, ?>> values = AttributeValue
                .with(SnakeCaseClass_.displayName, "v")
                .with(SnakeCaseClass_.someLabels, "someKey", "x")
                .build();

        assertIterableEquals(Lists.newArrayList(FieldPath.of("display_name"), FieldPath.of("some_labels", "someKey")),
                snake.getFieldPaths(values));
    }

    @Test
    void shouldTranslateObjectMapKeysWithTheHelpersStrategy() {
        final List<AttributeValue<SnakeCaseClass, ?>> values = AttributeValue
                .with(SnakeCaseClass_.displayName, "v")
                .with(SnakeCaseClass_.someLabels, "someKey", "x")
                .build();

        final Map<String, Object> map = snake.convertToObjectMap(values);

        assertThat(map).containsOnlyKeys("display_name", "some_labels");
        assertThat(map.get("display_name")).isEqualTo("v");
        assertThat(map.get("some_labels")).isEqualTo(Map.of("someKey", "x"));
    }

    @Test
    void shouldConvertConvertedAttributeValue() {
        final List<AttributeValue<Product, ?>> values = AttributeValue
                .with(Product_.price, new Money(1234, "EUR"))
                .with(Product_.regional, "de", new Money(300, "EUR"))
                .build();

        final Map<String, Object> map = attributeValueHelper.convertToObjectMap(values);

        assertThat(map.get("price")).isEqualTo("EUR:1234");
        assertThat(map.get("regional")).isEqualTo(Map.of("de", "EUR:300"));
    }

    @Test
    void shouldConvertTemporalValue() {
        final Date day = new java.util.GregorianCalendar(2020, java.util.Calendar.MARCH, 15, 13, 45, 59).getTime();
        final List<AttributeValue<TemporalClass, ?>> values = AttributeValue.with(TemporalClass_.birthDay, day).build();

        final Map<String, Object> map = attributeValueHelper.convertToObjectMap(values);

        assertThat(map).containsOnlyKeys("birthDay");
        assertThat(map.get("birthDay")).isEqualTo(new java.util.GregorianCalendar(2020, java.util.Calendar.MARCH, 15).getTime());
    }

    @Test
    void shouldConvertTemporalValueUnderTranslatedKey() {
        final Date day = new java.util.GregorianCalendar(2020, java.util.Calendar.MARCH, 15, 13, 45, 59).getTime();
        final List<AttributeValue<SnakeCaseClass, ?>> values = AttributeValue.with(SnakeCaseClass_.birthDay, day).build();

        final Map<String, Object> map = snake.convertToObjectMap(values);

        assertThat(map).containsOnlyKeys("birth_day");
        assertThat(map.get("birth_day")).isEqualTo(new java.util.GregorianCalendar(2020, java.util.Calendar.MARCH, 15).getTime());
    }

    @Test
    void shouldConvertLocalDateTemporalValue() {
        final List<AttributeValue<TemporalClass, ?>> values =
            AttributeValue.with(TemporalClass_.localDay, LocalDate.of(2020, 3, 15)).build();

        final Map<String, Object> map = attributeValueHelper.convertToObjectMap(values);

        assertThat(map).containsOnlyKeys("localDay");
        assertThat(map.get("localDay"))
            .isEqualTo(Date.from(LocalDate.of(2020, 3, 15).atStartOfDay().toInstant(java.time.ZoneOffset.UTC)));
    }

    @Test
    void shouldConvertLocalDateTimeTemporalValue() {
        final java.time.LocalDateTime moment = java.time.LocalDateTime.of(2020, 3, 15, 13, 45, 59);
        final List<AttributeValue<TemporalClass, ?>> values =
            AttributeValue.with(TemporalClass_.localMoment, moment).build();

        final Map<String, Object> map = attributeValueHelper.convertToObjectMap(values);

        assertThat(map).containsOnlyKeys("localMoment");
        assertThat(map.get("localMoment")).isEqualTo(Date.from(moment.toInstant(java.time.ZoneOffset.UTC)));
    }

    @Test
    void shouldKeepNullLocalDateTemporalValue() {
        final List<AttributeValue<TemporalClass, ?>> values =
            AttributeValue.with(TemporalClass_.localDay, (LocalDate) null).build();

        final Map<String, Object> map = attributeValueHelper.convertToObjectMap(values);

        assertThat(map).containsEntry("localDay", null);
    }

    @Test
    void shouldTranslateStoredNameWithTheHelpersStrategy() {
        assertThat(snake.storedName(SnakeCaseClass.class, "lastModified")).isEqualTo("last_modified");
        assertThat(attributeValueHelper.storedName(SnakeCaseClass.class, "lastModified")).isEqualTo("lastModified");
    }

    /** Two services with different strategies write one class under the names of their own strategy. */
    @Test
    void oneClassGetsTheNamesOfEachHelpersStrategy() {
        final List<AttributeValue<TestClass, ?>> values = AttributeValue
                .with(TestClass_.testValue, "v")
                .with(TestClass_.testMap, "someKey", "x")
                .build();

        assertIterableEquals(Lists.newArrayList(FieldPath.of("test_value"), FieldPath.of("test_map", "someKey")),
                snake.getFieldPaths(values));
        assertThat(snake.convertToObjectMap(values)).containsOnlyKeys("test_value", "test_map");
        assertIterableEquals(Lists.newArrayList(FieldPath.of("testValue"), FieldPath.of("testMap", "someKey")),
                attributeValueHelper.getFieldPaths(values));
        assertThat(attributeValueHelper.convertToObjectMap(values)).containsOnlyKeys("testValue", "testMap");
    }

    @Test
    void keyBasedFieldsAreTranslatedWithTheHelpersStrategy() {
        final List<AttributeValue<TestClass, ?>> keys = AttributeValue.with(TestClass_.testId, "t1").build();

        assertThat(snake.storedFields(keys, Map.of("testValue", "v"))).containsOnlyKeys("test_value");
        assertThat(attributeValueHelper.storedFields(keys, Map.of("testValue", "v"))).containsOnlyKeys("testValue");
    }

    @Test
    void keyBasedFieldsRejectNamesThatAreNotStoredProperties() {
        final List<AttributeValue<Note, ?>> noteKeys = AttributeValue.with(Note_.id, "n1").build();
        final List<AttributeValue<VersionedNote, ?>> versionedKeys = AttributeValue.with(VersionedNote_.id, "n1").build();

        assertThatThrownBy(() -> snake.storedFields(noteKeys, Map.of("scratch", "x")))
            .isExactlyInstanceOf(IllegalArgumentException.class).hasMessageContaining("scratch");
        assertThatThrownBy(() -> snake.storedFields(versionedKeys, Map.of("version", Instant.now())))
            .isExactlyInstanceOf(IllegalArgumentException.class).hasMessageContaining("version");
        assertThatThrownBy(() -> snake.storedFields(noteKeys, Map.of("noteTxt", "x")))
            .isExactlyInstanceOf(IllegalArgumentException.class).hasMessageContaining("noteTxt");
        assertThatThrownBy(() -> snake.storedFields(noteKeys, Map.of("tags.home", "x")))
            .isExactlyInstanceOf(IllegalArgumentException.class).hasMessageContaining("tags.home");
    }

    @Test
    void aHelperWithoutAStrategyIsRejected() {
        assertThrows(NullPointerException.class, () -> new AttributeValueHelper(null));
    }
}
