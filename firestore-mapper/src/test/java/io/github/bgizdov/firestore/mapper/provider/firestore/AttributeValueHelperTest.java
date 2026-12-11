package io.github.bgizdov.firestore.mapper.provider.firestore;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertIterableEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.assertj.core.api.Assertions.assertThat;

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
import io.github.bgizdov.firestore.mapper.it.entity.Product_;
import io.github.bgizdov.firestore.mapper.exception.PersistenceException;
import io.github.bgizdov.firestore.mapper.metadata.AttributeValue;
import io.github.bgizdov.firestore.mapper.metadata.MetadataProcessor;
import io.github.bgizdov.firestore.mapper.metadata.ValuePath;
import io.github.bgizdov.firestore.mapper.util.ClassMapper;
import io.github.bgizdov.firestore.mapper.util.PropertyNamingStrategies;
import java.time.LocalDate;
import java.util.Date;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.apache.commons.lang3.RandomStringUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AttributeValueHelperTest {

    private AttributeValueHelper attributeValueHelper;

    /**
     * The mapping of a class is cached for the JVM with the strategy current when it is built.
     * SnakeCaseClass (used only here) is built with SNAKE_CASE, TestClass with the default NONE.
     */
    @BeforeAll
    static void buildMappings() {
        MetadataProcessor.init("io.github.bgizdov.firestore.mapper.entity");
        EntityHelper.INSTANCE.setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);
        ClassMapper.getBeanMapper(SnakeCaseClass.class);
        EntityHelper.INSTANCE.setPropertyNamingStrategy(null);
        ClassMapper.getBeanMapper(TestClass.class);
        ClassMapper.getBeanMapper(TemporalClass.class);
    }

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
    void shouldTranslateFieldPathsWithTheMappingStrategy() {
        final List<AttributeValue<SnakeCaseClass, ?>> values = AttributeValue
                .with(SnakeCaseClass_.displayName, "v")
                .with(SnakeCaseClass_.someLabels, "someKey", "x")
                .build();

        // the current strategy is NONE; the mapping of SnakeCaseClass was built with SNAKE_CASE
        assertIterableEquals(Lists.newArrayList(FieldPath.of("display_name"), FieldPath.of("some_labels", "someKey")),
                attributeValueHelper.getFieldPaths(values));
    }

    @Test
    void shouldTranslateObjectMapKeysWithTheMappingStrategy() {
        final List<AttributeValue<SnakeCaseClass, ?>> values = AttributeValue
                .with(SnakeCaseClass_.displayName, "v")
                .with(SnakeCaseClass_.someLabels, "someKey", "x")
                .build();

        final Map<String, Object> map = attributeValueHelper.convertToObjectMap(values);

        assertThat(map).containsOnlyKeys("display_name", "some_labels");
        assertThat(map.get("display_name")).isEqualTo("v");
        assertThat(map.get("some_labels")).isEqualTo(Map.of("someKey", "x"));
    }

    @Test
    void shouldConvertConvertedAttributeValue() {
        MetadataProcessor.init("io.github.bgizdov.firestore.mapper.it.entity");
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

        final Map<String, Object> map = attributeValueHelper.convertToObjectMap(values);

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
    void shouldTranslateStoredNameWithTheMappingStrategy() {
        assertThat(attributeValueHelper.storedName(SnakeCaseClass.class, "lastModified")).isEqualTo("last_modified");
    }

    /**
     * set(entity, attribute) serializes the entity with its cached mapping. Every attribute-based
     * name must agree with that mapping, even if the strategy changed after it was built.
     */
    @Test
    void shouldIgnoreAStrategySetAfterTheMappingWasBuilt() {
        EntityHelper.INSTANCE.setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);
        final List<AttributeValue<TestClass, ?>> values = AttributeValue
                .with(TestClass_.testValue, "v")
                .with(TestClass_.testMap, "someKey", "x")
                .build();

        assertIterableEquals(Lists.newArrayList(FieldPath.of("testValue"), FieldPath.of("testMap", "someKey")),
                attributeValueHelper.getFieldPaths(values));
        assertThat(attributeValueHelper.convertToObjectMap(values)).containsOnlyKeys("testValue", "testMap");
        assertThat(attributeValueHelper.storedName(TestClass.class, "testValue")).isEqualTo("testValue");
    }
}
