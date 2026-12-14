package io.github.bgizdov.firestore.mapper.util;

import com.google.cloud.Timestamp;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InstantMappingTest {

    private static final Instant INSTANT = Instant.ofEpochSecond(1_700_000_000, 123_456_000);
    private static final Timestamp STAMP = Timestamp.ofTimeSecondsAndNanos(1_700_000_000, 123_456_000);

    public static class Event {
        private Instant at;
        private List<Instant> list;
        private Map<String, Instant> map;

        public Instant getAt() {
            return at;
        }

        public void setAt(Instant at) {
            this.at = at;
        }

        public List<Instant> getList() {
            return list;
        }

        public void setList(List<Instant> list) {
            this.list = list;
        }

        public Map<String, Instant> getMap() {
            return map;
        }

        public void setMap(Map<String, Instant> map) {
            this.map = map;
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> ser(Object o) {
        return (Map<String, Object>) ClassMapper.serialize(o, PropertyNamingStrategies.NONE);
    }

    @Test
    void instantIsWrittenAsTimestamp() {
        assertEquals(STAMP, ClassMapper.serialize(INSTANT, PropertyNamingStrategies.NONE));
    }

    @Test
    void instantIsReadFromTimestamp() {
        Event e = NamingStrategyClassMapper.convertToCustomClass(Map.of("at", STAMP), Event.class, null, PropertyNamingStrategies.NONE);
        assertEquals(INSTANT, e.getAt());
    }

    @Test
    void instantIsReadFromDate() {
        Event e = NamingStrategyClassMapper.convertToCustomClass(
                Map.of("at", java.util.Date.from(Instant.ofEpochSecond(1_700_000_000, 123_000_000))),
                Event.class, null, PropertyNamingStrategies.NONE);
        assertEquals(Instant.ofEpochSecond(1_700_000_000, 123_000_000), e.getAt());
    }

    @Test
    void nullInstantStaysNull() {
        Event e = new Event();
        Map<String, Object> out = ser(e);
        assertTrue(out.containsKey("at"));
        assertNull(out.get("at"));
        Event back = NamingStrategyClassMapper.convertToCustomClass(out, Event.class, null, PropertyNamingStrategies.NONE);
        assertNull(back.getAt());
    }

    @Test
    void instantInListAndMapValues() {
        Event e = new Event();
        e.setList(List.of(INSTANT));
        e.setMap(Map.of("k", INSTANT));
        Map<String, Object> out = ser(e);
        assertEquals(List.of(STAMP), out.get("list"));
        assertEquals(Map.of("k", STAMP), out.get("map"));
        Event back = NamingStrategyClassMapper.convertToCustomClass(out, Event.class, null, PropertyNamingStrategies.NONE);
        assertEquals(List.of(INSTANT), back.getList());
        assertEquals(Map.of("k", INSTANT), back.getMap());
    }
}
