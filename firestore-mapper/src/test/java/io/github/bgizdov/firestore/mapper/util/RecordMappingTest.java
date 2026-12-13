package io.github.bgizdov.firestore.mapper.util;

import com.google.cloud.firestore.annotation.PropertyName;
import io.github.bgizdov.firestore.mapper.convert.Convert;
import io.github.bgizdov.firestore.mapper.entity.Entity;
import io.github.bgizdov.firestore.mapper.it.entity.Dimensions;
import io.github.bgizdov.firestore.mapper.it.entity.Money;
import io.github.bgizdov.firestore.mapper.it.entity.MoneyConverter;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RecordMappingTest {

    public static class Box {
        private Dimensions size;
        private List<Dimensions> boxes;
        private Map<String, Dimensions> byRoom;

        public Dimensions getSize() {
            return size;
        }

        public void setSize(Dimensions size) {
            this.size = size;
        }

        public List<Dimensions> getBoxes() {
            return boxes;
        }

        public void setBoxes(List<Dimensions> boxes) {
            this.boxes = boxes;
        }

        public Map<String, Dimensions> getByRoom() {
            return byRoom;
        }

        public void setByRoom(Map<String, Dimensions> byRoom) {
            this.byRoom = byRoom;
        }
    }

    public record Crate(String label, Dimensions inner) {
    }

    public record Priced(String name, @Convert(MoneyConverter.class) Money total) {
    }

    public record Strict(String name) {
        public Strict {
            if (name == null) {
                throw new IllegalArgumentException("name must not be null");
            }
        }
    }

    public record Route(String startCity, int stopCount) {
    }

    public record Shaped(Runnable action) {
    }

    public record Generic<T>(T value) {
    }

    public record Wrapper(Money price) {
    }

    @Entity("bad")
    public record EntityRecord(String name) {
    }

    @Entity("renamed")
    public record RenamedEntity(String id, @PropertyName("label") String title, String version) {
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> ser(Object o) {
        return (Map<String, Object>) ClassMapper.serialize(o, PropertyNamingStrategies.NONE);
    }

    @Test
    void nestedRecordIsWrittenFromAccessors() {
        Box box = new Box();
        box.setSize(new Dimensions(1.5, 2.5, "cm"));

        Map<String, Object> map = ser(box);

        assertEquals(Map.of("width", 1.5, "height", 2.5, "unit", "cm"), map.get("size"));
    }

    @Test
    void nestedRecordIsReadThroughCanonicalConstructor() {
        Map<String, Object> stored = Map.of("size", Map.of("width", 1.5, "height", 2.5, "unit", "cm"));

        Box box = NamingStrategyClassMapper.convertToCustomClass(stored, Box.class, null, PropertyNamingStrategies.NONE);

        assertEquals(new Dimensions(1.5, 2.5, "cm"), box.getSize());
    }

    @Test
    void missingComponentsGiveNullOrPrimitiveDefault() {
        Map<String, Object> stored = Map.of("size", Map.of("height", 2.5));

        Box box = NamingStrategyClassMapper.convertToCustomClass(stored, Box.class, null, PropertyNamingStrategies.NONE);

        assertEquals(0.0, box.getSize().width());
        assertEquals(2.5, box.getSize().height());
        assertNull(box.getSize().unit());
    }

    @Test
    void recordListAndMapValues() {
        Box box = new Box();
        box.setBoxes(List.of(new Dimensions(1, 2, "cm"), new Dimensions(3, 4, "m")));
        box.setByRoom(Map.of("kitchen", new Dimensions(5, 6, "m")));

        Map<String, Object> map = ser(box);
        assertEquals(List.of(Map.of("width", 1.0, "height", 2.0, "unit", "cm"),
                Map.of("width", 3.0, "height", 4.0, "unit", "m")), map.get("boxes"));
        assertEquals(Map.of("kitchen", Map.of("width", 5.0, "height", 6.0, "unit", "m")), map.get("byRoom"));

        Box back = NamingStrategyClassMapper.convertToCustomClass(map, Box.class, null, PropertyNamingStrategies.NONE);
        assertEquals(box.getBoxes(), back.getBoxes());
        assertEquals(box.getByRoom(), back.getByRoom());
    }

    @Test
    void nestedRecordInsideRecord() {
        Crate crate = new Crate("c1", new Dimensions(1, 2, "cm"));

        Map<String, Object> map = ser(crate);
        assertEquals(Map.of("label", "c1", "inner", Map.of("width", 1.0, "height", 2.0, "unit", "cm")), map);

        Crate back = RecordMapper.deserialize(map, Crate.class, new NamingStrategyClassMapper.DeserializeContext(
                NamingStrategyClassMapper.ErrorPath.EMPTY, null, PropertyNamingStrategies.NONE));
        assertEquals(crate, back);
    }

    @Test
    void recordComponentWithConvert() {
        Priced priced = new Priced("p", new Money(1234, "EUR"));

        Map<String, Object> map = ser(priced);
        assertEquals(Map.of("name", "p", "total", "EUR:1234"), map);

        Priced back = RecordMapper.deserialize(map, Priced.class, new NamingStrategyClassMapper.DeserializeContext(
                NamingStrategyClassMapper.ErrorPath.EMPTY, null, PropertyNamingStrategies.NONE));
        assertEquals(priced, back);
    }

    @Test
    void recordStoredNamesFollowNamingStrategy() {
        @SuppressWarnings("unchecked")
        Map<String, Object> map = (Map<String, Object>) ClassMapper.serialize(new Route("Sofia", 3),
                PropertyNamingStrategies.SNAKE_CASE);
        assertEquals(Map.of("start_city", "Sofia", "stop_count", 3), map);

        Route back = RecordMapper.deserialize(map, Route.class, new NamingStrategyClassMapper.DeserializeContext(
                NamingStrategyClassMapper.ErrorPath.EMPTY, null, PropertyNamingStrategies.SNAKE_CASE));
        assertEquals(new Route("Sofia", 3), back);
    }

    @Test
    void oneRecordTypeMapsUnderEitherStrategy() {
        assertEquals(Map.of("startCity", "Sofia", "stopCount", 3), ser(new Route("Sofia", 3)));
        assertEquals(Map.of("start_city", "Sofia", "stop_count", 3),
                ClassMapper.serialize(new Route("Sofia", 3), PropertyNamingStrategies.SNAKE_CASE));

        Route plain = RecordMapper.deserialize(Map.of("startCity", "Plovdiv", "stopCount", 2), Route.class,
                new NamingStrategyClassMapper.DeserializeContext(
                        NamingStrategyClassMapper.ErrorPath.EMPTY, null, PropertyNamingStrategies.NONE));
        assertEquals(new Route("Plovdiv", 2), plain);
    }

    @Test
    void constructorExceptionIsDeserializeError() {
        RuntimeException e = assertThrows(RuntimeException.class,
                () -> RecordMapper.deserialize(new HashMap<>(), Strict.class,
                        new NamingStrategyClassMapper.DeserializeContext(
                                NamingStrategyClassMapper.ErrorPath.EMPTY, null, PropertyNamingStrategies.NONE)));

        assertTrue(e.getMessage().startsWith("Could not deserialize object."), e.getMessage());
        assertTrue(e.getMessage().contains("Strict"), e.getMessage());
        assertTrue(e.getMessage().contains("name"), e.getMessage());
        assertTrue(e.getMessage().contains("name must not be null"), e.getMessage());
        assertTrue(e.getCause() instanceof IllegalArgumentException, "cause kept: " + e.getCause());
    }

    private static RuntimeException failToRead(Class<?> type, Map<String, Object> stored) {
        return assertThrows(RuntimeException.class, () -> RecordMapper.deserialize(stored, type,
                new NamingStrategyClassMapper.DeserializeContext(NamingStrategyClassMapper.ErrorPath.EMPTY, null, PropertyNamingStrategies.NONE)));
    }

    @Test
    void interfaceComponentFailsNamingRecordAndComponent() {
        RuntimeException e = failToRead(Shaped.class, Map.of("action", Map.of("a", 1)));

        assertTrue(e.getMessage().startsWith("Could not deserialize object."), e.getMessage());
        assertTrue(e.getMessage().contains(Shaped.class.getName()), e.getMessage());
        assertTrue(e.getMessage().contains("action"), e.getMessage());
        assertTrue(e.getCause() != null);
    }

    @Test
    void typeVariableComponentFailsNamingRecordAndComponent() {
        RuntimeException e = failToRead(Generic.class, Map.of("value", "x"));

        assertTrue(e.getMessage().startsWith("Could not deserialize object."), e.getMessage());
        assertTrue(e.getMessage().contains(Generic.class.getName()), e.getMessage());
        assertTrue(e.getMessage().contains("value"), e.getMessage());
    }

    @Test
    void componentOfWrongStoredTypeNamesRecordAndComponent() {
        RuntimeException e = failToRead(Crate.class, Map.of("label", "c", "inner", "not a map"));

        assertTrue(e.getMessage().contains(Crate.class.getName()), e.getMessage());
        assertTrue(e.getMessage().contains("inner"), e.getMessage());
    }

    @Test
    void scalarForRecordComponentIsDeserializeError() {
        RuntimeException e = failToRead(Wrapper.class, Map.of("price", 5L));

        assertTrue(e.getMessage().startsWith("Could not deserialize object."), e.getMessage());
        assertTrue(e.getMessage().contains(Wrapper.class.getName()), e.getMessage());
    }

    @Test
    void entityRecordIsAccepted() {
        final BeanMapper<EntityRecord> mapper = ClassMapper.getBeanMapper(EntityRecord.class);

        assertTrue(mapper.isRecord());
        assertTrue(mapper.hasProperty("name"));
    }

    @Test
    void anEntityRecordIsReadByComponentNamesWithTheGivenValuesWinning() {
        final Map<String, Object> stored = Map.of("id", "stored id", "title", "t", "label", "l", "version", "old");
        final Map<String, Object> values = new HashMap<>();
        values.put("id", "path id");
        values.put("version", null);

        RenamedEntity back = RecordMapper.deserializeEntity(stored, RenamedEntity.class,
                new NamingStrategyClassMapper.DeserializeContext(
                        NamingStrategyClassMapper.ErrorPath.EMPTY, null, PropertyNamingStrategies.NONE), values);

        assertEquals(new RenamedEntity("path id", "t", null), back);
    }
}
