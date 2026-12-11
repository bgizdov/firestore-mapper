package io.github.bgizdov.firestore.mapper.util;

import io.github.bgizdov.firestore.mapper.convert.Converter;
import io.github.bgizdov.firestore.mapper.entity.EntityDeclarationException;
import io.github.bgizdov.firestore.mapper.it.entity.Money;
import io.github.bgizdov.firestore.mapper.it.entity.MoneyConverter;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ConverterRegistryTest {

    public static class IntegerStored implements Converter<Money, Integer> {
        @Override
        public Integer toStored(Money value) {
            return 0;
        }

        @Override
        public Money fromStored(Integer stored) {
            return null;
        }
    }

    public static class NoDefaultConstructor implements Converter<Money, String> {
        public NoDefaultConstructor(String unused) {
        }

        @Override
        public String toStored(Money value) {
            return "";
        }

        @Override
        public Money fromStored(String stored) {
            return null;
        }
    }

    @SuppressWarnings("rawtypes")
    public static class RawConverter implements Converter {
        @Override
        public Object toStored(Object value) {
            return value;
        }

        @Override
        public Object fromStored(Object stored) {
            return stored;
        }
    }

    public abstract static class Base<J, S> implements Converter<J, S> {
    }

    public static class ViaSuperclass extends Base<Money, String> {
        @Override
        public String toStored(Money value) {
            return "";
        }

        @Override
        public Money fromStored(String stored) {
            return null;
        }
    }

    @Test
    void instanceIsCachedPerClass() {
        assertSame(ConverterRegistry.instance(MoneyConverter.class),
                ConverterRegistry.instance(MoneyConverter.class));
    }

    @Test
    void resolvesJavaAndStoredTypes() {
        assertEquals(Money.class, ConverterRegistry.javaType(MoneyConverter.class));
        assertEquals(String.class, ConverterRegistry.storedType(MoneyConverter.class));
    }

    @Test
    void resolvesTypesThroughSuperclass() {
        assertEquals(Money.class, ConverterRegistry.javaType(ViaSuperclass.class));
        assertEquals(String.class, ConverterRegistry.storedType(ViaSuperclass.class));
    }

    @Test
    void rejectsNonNativeStoredType() {
        EntityDeclarationException e = assertThrows(EntityDeclarationException.class,
                () -> ConverterRegistry.instance(IntegerStored.class));
        assertTrue(e.getMessage().contains(IntegerStored.class.getName()), e.getMessage());
        assertTrue(e.getMessage().contains("Integer"), e.getMessage());
    }

    @Test
    void rejectsConverterWithoutNoArgConstructor() {
        EntityDeclarationException e = assertThrows(EntityDeclarationException.class,
                () -> ConverterRegistry.instance(NoDefaultConstructor.class));
        assertTrue(e.getMessage().contains(NoDefaultConstructor.class.getName()), e.getMessage());
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void rejectsRawConverter() {
        Class<? extends Converter<?, ?>> raw = (Class) RawConverter.class;
        EntityDeclarationException e = assertThrows(EntityDeclarationException.class,
                () -> ConverterRegistry.javaType(raw));
        assertTrue(e.getMessage().contains(RawConverter.class.getName()), e.getMessage());
    }

    @Test
    void roundTripsThroughTheInstance() {
        Converter<Object, Object> c = ConverterRegistry.instance(MoneyConverter.class);
        assertEquals("EUR:1234", c.toStored(new Money(1234, "EUR")));
        assertEquals(new Money(1234, "EUR"), c.fromStored("EUR:1234"));
    }
}
