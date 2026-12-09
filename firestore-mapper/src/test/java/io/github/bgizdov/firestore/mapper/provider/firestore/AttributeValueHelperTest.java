package io.github.bgizdov.firestore.mapper.provider.firestore;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertIterableEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.assertj.core.api.Assertions.assertThat;

import com.google.cloud.firestore.FieldPath;
import com.google.common.collect.Lists;
import io.github.bgizdov.firestore.mapper.entity.TemporalClass;
import io.github.bgizdov.firestore.mapper.entity.TemporalClass_;
import io.github.bgizdov.firestore.mapper.entity.TestClass;
import io.github.bgizdov.firestore.mapper.entity.TestClass_;
import io.github.bgizdov.firestore.mapper.exception.PersistenceException;
import io.github.bgizdov.firestore.mapper.metadata.AttributeValue;
import io.github.bgizdov.firestore.mapper.metadata.MetadataProcessor;
import io.github.bgizdov.firestore.mapper.metadata.ValuePath;
import io.github.bgizdov.firestore.mapper.util.PropertyNamingStrategies;
import java.time.LocalDate;
import java.util.Date;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.apache.commons.lang3.RandomStringUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AttributeValueHelperTest {

    private AttributeValueHelper attributeValueHelper;

    @BeforeEach
    void setUp() {
        attributeValueHelper = new AttributeValueHelper();
        MetadataProcessor.init("io.github.bgizdov.firestore.mapper.entity");
    }

    @AfterEach
    void resetNamingStrategy() {
        EntityHelper.INSTANCE.setPropertyNamingStrategy(null);
    }

    @Test
    void shouldCreateEntityForGivenAttributeValues() {

        final String id = RandomStringUtils.randomAlphanumeric(3);
        final String value = RandomStringUtils.randomAlphanumeric(5);
        final TestClass testEntity = attributeValueHelper.createEntity(AttributeValue
                .with(TestClass_.testId, id)
                .with(TestClass_.testValue, value)
                .build());

        assertNotNull(testEntity);
        assertEquals(id, testEntity.getTestId());
        assertEquals(value, testEntity.getTestValue());
        assertNull(testEntity.getTestMap());
    }

    @Test
    void shouldThrowExceptionWhenCreateEntityForGivenAttributeValuesWithoutId() {

        final String value = RandomStringUtils.randomAlphanumeric(5);
        assertThrows(PersistenceException.class, () -> attributeValueHelper.createEntity(AttributeValue
                .with(TestClass_.testValue, value)
                .build()));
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
    void shouldTranslateFieldPathsWithStrategy() {
        EntityHelper.INSTANCE.setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);
        final List<AttributeValue<TestClass, ?>> values = AttributeValue
                .with(TestClass_.testValue, "v")
                .with(TestClass_.testMap, "someKey", "x")
                .build();

        assertIterableEquals(Lists.newArrayList(FieldPath.of("test_value"), FieldPath.of("test_map", "someKey")),
                attributeValueHelper.getFieldPaths(values));
    }

    @Test
    void shouldTranslateObjectMapKeysWithStrategy() {
        EntityHelper.INSTANCE.setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);
        final List<AttributeValue<TestClass, ?>> values = AttributeValue
                .with(TestClass_.testValue, "v")
                .with(TestClass_.testMap, "someKey", "x")
                .build();

        final Map<String, Object> map = attributeValueHelper.convertToObjectMap(values);

        assertThat(map).containsOnlyKeys("test_value", "test_map");
        assertThat(map.get("test_value")).isEqualTo("v");
        assertThat(map.get("test_map")).isEqualTo(Map.of("someKey", "x"));
    }

    @Test
    void shouldConvertTemporalValueUnderTranslatedKey() {
        final Date day = new java.util.GregorianCalendar(2020, java.util.Calendar.MARCH, 15, 13, 45, 59).getTime();
        final List<AttributeValue<TemporalClass, ?>> values = AttributeValue.with(TemporalClass_.birthDay, day).build();
        final Object expected = attributeValueHelper.convertToObjectMap(values).get("birthDay");
        assertThat(expected).isEqualTo(new java.util.GregorianCalendar(2020, java.util.Calendar.MARCH, 15).getTime());

        EntityHelper.INSTANCE.setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);
        final Map<String, Object> map = attributeValueHelper.convertToObjectMap(values);

        assertThat(map).containsOnlyKeys("birth_day");
        assertThat(map.get("birth_day")).isEqualTo(expected);
    }

    @Test
    void shouldTranslateStoredName() {
        EntityHelper.INSTANCE.setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);

        assertThat(attributeValueHelper.storedName("testValue")).isEqualTo("test_value");
    }
}
