package io.github.bgizdov.firestore.mapper.util;

import io.github.bgizdov.firestore.mapper.convert.Convert;
import io.github.bgizdov.firestore.mapper.convert.Converter;
import io.github.bgizdov.firestore.mapper.entity.EntityDeclarationException;
import io.github.bgizdov.firestore.mapper.entity.Temporal;
import io.github.bgizdov.firestore.mapper.entity.TemporalType;
import io.github.bgizdov.firestore.mapper.it.entity.Money;
import io.github.bgizdov.firestore.mapper.it.entity.MoneyConverter;
import com.google.cloud.firestore.annotation.PropertyName;
import org.junit.jupiter.api.Test;

import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConvertFieldTest {

    static final AtomicInteger CALLS = new AtomicInteger();

    public static class CountingConverter implements Converter<Money, String> {
        @Override
        public String toStored(Money value) {
            CALLS.incrementAndGet();
            return value.currency() + ":" + value.cents();
        }

        @Override
        public Money fromStored(String stored) {
            CALLS.incrementAndGet();
            return new MoneyConverter().fromStored(stored);
        }
    }

    public static class Priced {
        @Convert(MoneyConverter.class)
        private Money price;
        @Convert(MoneyConverter.class)
        private List<Money> history;
        @Convert(MoneyConverter.class)
        private Map<String, Money> regional;

        public Money getPrice() {
            return price;
        }

        public void setPrice(Money price) {
            this.price = price;
        }

        public List<Money> getHistory() {
            return history;
        }

        public void setHistory(List<Money> history) {
            this.history = history;
        }

        public Map<String, Money> getRegional() {
            return regional;
        }

        public void setRegional(Map<String, Money> regional) {
            this.regional = regional;
        }
    }

    public static class Counted {
        @Convert(CountingConverter.class)
        private Money price;
        @Convert(CountingConverter.class)
        private List<Money> history;

        public Money getPrice() {
            return price;
        }

        public void setPrice(Money price) {
            this.price = price;
        }

        public List<Money> getHistory() {
            return history;
        }

        public void setHistory(List<Money> history) {
            this.history = history;
        }
    }

    public static class WithTemporal {
        @Convert(MoneyConverter.class)
        @Temporal(TemporalType.DATE)
        private Date when;

        public Date getWhen() {
            return when;
        }

        public void setWhen(Date when) {
            this.when = when;
        }
    }

    public static class WrongType {
        @Convert(MoneyConverter.class)
        private String price;

        public String getPrice() {
            return price;
        }

        public void setPrice(String price) {
            this.price = price;
        }
    }

    public static class WrongElement {
        @Convert(MoneyConverter.class)
        private List<String> prices;

        public List<String> getPrices() {
            return prices;
        }

        public void setPrices(List<String> prices) {
            this.prices = prices;
        }
    }

    public static class SnakePriced {
        @Convert(MoneyConverter.class)
        private Money displayPrice;
        @Convert(MoneyConverter.class)
        private List<Money> priceHistory;

        public Money getDisplayPrice() {
            return displayPrice;
        }

        public void setDisplayPrice(Money displayPrice) {
            this.displayPrice = displayPrice;
        }

        public List<Money> getPriceHistory() {
            return priceHistory;
        }

        public void setPriceHistory(List<Money> priceHistory) {
            this.priceHistory = priceHistory;
        }
    }

    public static class Renamed {
        @Convert(MoneyConverter.class)
        private Money price;

        @PropertyName("cost")
        public Money getPrice() {
            return price;
        }

        @PropertyName("cost")
        public void setPrice(Money price) {
            this.price = price;
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> ser(Object o) {
        return (Map<String, Object>) ClassMapper.serialize(o, PropertyNamingStrategies.NONE);
    }

    @Test
    void convertedFieldIsWrittenWithConverter() {
        Priced priced = new Priced();
        priced.setPrice(new Money(1234, "EUR"));

        assertEquals("EUR:1234", ser(priced).get("price"));
    }

    @Test
    void convertedListAndMapPerElement() {
        Priced priced = new Priced();
        priced.setHistory(List.of(new Money(1, "EUR"), new Money(2, "USD")));
        priced.setRegional(Map.of("de", new Money(300, "EUR")));

        Map<String, Object> map = ser(priced);

        assertEquals(List.of("EUR:1", "USD:2"), map.get("history"));
        assertEquals(Map.of("de", "EUR:300"), map.get("regional"));
    }

    @Test
    void nullBypassesConverter() {
        CALLS.set(0);
        Counted counted = new Counted();

        Map<String, Object> map = ser(counted);

        assertEquals(0, CALLS.get());
        assertTrue(map.containsKey("price"));
        assertNull(map.get("price"));
        assertNull(map.get("history"));

        Map<String, Object> stored = new HashMap<>();
        stored.put("price", null);
        Counted read = NamingStrategyClassMapper.convertToCustomClass(stored, Counted.class, null, PropertyNamingStrategies.NONE);
        assertEquals(0, CALLS.get());
        assertNull(read.getPrice());
    }

    @Test
    void convertedFieldIsReadBack() {
        Priced priced = new Priced();
        priced.setPrice(new Money(1234, "EUR"));
        priced.setHistory(List.of(new Money(1, "EUR")));
        priced.setRegional(Map.of("de", new Money(300, "EUR")));

        Priced read = NamingStrategyClassMapper.convertToCustomClass(ser(priced), Priced.class, null, PropertyNamingStrategies.NONE);

        assertEquals(new Money(1234, "EUR"), read.getPrice());
        assertEquals(List.of(new Money(1, "EUR")), read.getHistory());
        assertEquals(Map.of("de", new Money(300, "EUR")), read.getRegional());
    }

    @Test
    void convertWinsOverRecordHandling() {
        Priced priced = new Priced();
        priced.setPrice(new Money(5, "USD"));

        assertEquals("USD:5", ser(priced).get("price"));
    }

    @Test
    void convertWithTemporalIsRejected() {
        EntityDeclarationException e = assertThrows(EntityDeclarationException.class,
                () -> ClassMapper.getBeanMapper(WithTemporal.class));
        assertTrue(e.getMessage().contains(WithTemporal.class.getName()), e.getMessage());
        assertTrue(e.getMessage().contains("when"), e.getMessage());
    }

    @Test
    void converterJavaTypeMismatchIsRejected() {
        EntityDeclarationException e = assertThrows(EntityDeclarationException.class,
                () -> ClassMapper.getBeanMapper(WrongType.class));
        assertTrue(e.getMessage().contains(WrongType.class.getName()), e.getMessage());
        assertTrue(e.getMessage().contains("price"), e.getMessage());
    }

    @Test
    void converterOnListWithWrongElementTypeIsRejected() {
        EntityDeclarationException e = assertThrows(EntityDeclarationException.class,
                () -> ClassMapper.getBeanMapper(WrongElement.class));
        assertTrue(e.getMessage().contains(WrongElement.class.getName()), e.getMessage());
        assertTrue(e.getMessage().contains("prices"), e.getMessage());
    }

    @Test
    void convertedFieldRoundTripsUnderSnakeCase() {
        SnakePriced snake = new SnakePriced();
        snake.setDisplayPrice(new Money(1234, "EUR"));
        snake.setPriceHistory(List.of(new Money(1, "USD")));

        @SuppressWarnings("unchecked")
        Map<String, Object> map = (Map<String, Object>) ClassMapper.serialize(snake, PropertyNamingStrategies.SNAKE_CASE);
        assertEquals("EUR:1234", map.get("display_price"));
        assertEquals(List.of("USD:1"), map.get("price_history"));

        SnakePriced read = NamingStrategyClassMapper.convertToCustomClass(map, SnakePriced.class, null,
                PropertyNamingStrategies.SNAKE_CASE);
        assertEquals(new Money(1234, "EUR"), read.getDisplayPrice());
        assertEquals(List.of(new Money(1, "USD")), read.getPriceHistory());
    }

    @Test
    void convertedFieldIsReadThroughPropertyName() {
        Renamed read = NamingStrategyClassMapper.convertToCustomClass(Map.of("cost", "EUR:5"), Renamed.class, null, PropertyNamingStrategies.NONE);

        assertEquals(new Money(5, "EUR"), read.getPrice());
    }

    @Test
    void wrongStoredTypeFailsAsDeserializeError() {
        RuntimeException e = assertThrows(RuntimeException.class,
                () -> NamingStrategyClassMapper.convertToCustomClass(Map.of("price", 5L), Priced.class, null, PropertyNamingStrategies.NONE));
        assertTrue(e.getMessage().startsWith("Could not deserialize object."), e.getMessage());
        assertTrue(e.getMessage().contains("price"), e.getMessage());
        assertInstanceOf(ClassCastException.class, e.getCause());
    }
}
