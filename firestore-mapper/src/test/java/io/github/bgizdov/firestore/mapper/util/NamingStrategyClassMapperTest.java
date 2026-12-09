package io.github.bgizdov.firestore.mapper.util;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.google.cloud.Timestamp;
import com.google.cloud.firestore.Blob;
import com.google.cloud.firestore.FieldValue;
import com.google.cloud.firestore.GeoPoint;
import com.google.cloud.firestore.annotation.DocumentId;
import com.google.cloud.firestore.annotation.Exclude;
import com.google.cloud.firestore.annotation.IgnoreExtraProperties;
import com.google.cloud.firestore.annotation.PropertyName;
import com.google.cloud.firestore.annotation.ServerTimestamp;
import com.google.cloud.firestore.annotation.ThrowOnExtraProperties;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Pins the behaviour of the read-side mapper (a fork of the Firestore SDK's custom class mapper) as it is today:
 * plain-Java-type conversion in both directions, every supported and unsupported target type, bean declaration
 * rules and error messages.
 */
class NamingStrategyClassMapperTest {

    public enum Color {
        RED,
        @PropertyName("dark-green") GREEN
    }

    public static class Inner {
        public String label;
        public Long amount;
    }

    public static class Scalars {
        public int primitiveInt;
        public Integer boxedInt;
        public long primitiveLong;
        public Long boxedLong;
        public double primitiveDouble;
        public float primitiveFloat;
        public BigDecimal decimal;
        public boolean flag;
        public String text;
        public Date date;
        public LocalDate localDate;
        public LocalDateTime localDateTime;
        public Timestamp timestamp;
        public GeoPoint geoPoint;
        public Blob blob;
        public Color color;
        public Object anything;
    }

    public static class Containers {
        public List<String> names;
        public ArrayList<String> arrayList;
        public LinkedList<Integer> linkedList;
        public Map<String, Long> counts;
        public LinkedHashMap<String, String> linkedMap;
        public List<Inner> inners;
        public Map<String, Inner> innerByKey;
        public List<? extends Long> wildcardNumbers;
        public Inner inner;
    }

    public static class Box<T> {
        public T value;
    }

    public static class BoxHolder {
        public Box<String> box;
    }

    public static class RawBoxHolder {
        public Box rawBox;
    }

    public static class SetHolder {
        public Set<String> values;
    }

    public static class IntKeyMapHolder {
        public Map<Integer, String> values;
    }

    public static class NumberHolder {
        public List<? extends Number> values;
    }

    public static class PlainNumberHolder {
        public Number value;
    }

    public static class LowerBoundHolder {
        public List<? super Integer> values;
    }

    public static class GenericArrayHolder {
        public List<String>[] values;
    }

    public static class ArrayHolder {
        public String[] values;
    }

    public static class ShortHolder {
        public short value;
    }

    public static class CharHolder {
        public char value;
    }

    public static class NoDefaultConstructor {
        public int value;

        public NoDefaultConstructor(int value) {
            this.value = value;
        }
    }

    public static class NoDefaultHolder {
        public NoDefaultConstructor child;
    }

    public static class NoProperties {
    }

    @ThrowOnExtraProperties
    public static class Strict {
        public String known;
    }

    @IgnoreExtraProperties
    public static class Lenient {
        public String known;
    }

    public static class Tolerant {
        public String known;
    }

    public static class Plain {
        public String known;
    }

    public static class WithAccessors {
        private String name;
        private int ignoredFromWire;
        private String secret = "hidden";

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public boolean isActive() {
            return true;
        }

        @Exclude
        public String getSecret() {
            return secret;
        }

        public int getIgnoredFromWire() {
            return ignoredFromWire;
        }

        public void setIgnoredFromWire(int ignoredFromWire) {
            this.ignoredFromWire = ignoredFromWire;
        }

        @PropertyName("renamed")
        public String getOriginal() {
            return "o";
        }

        @PropertyName("renamed")
        public void setOriginal(String original) {
            this.name = original;
        }
    }

    public static class WithDocumentId {
        @DocumentId
        public String id;
        public String title;
    }

    public static class BadDocumentIdField {
        @DocumentId
        public Integer id;
    }

    public static class BadDocumentIdGetter {
        private Integer id;

        @DocumentId
        public Integer getId() {
            return id;
        }
    }

    public static class BadDocumentIdSetter {
        public Integer id;

        @DocumentId
        public void setId(Integer id) {
            this.id = id;
        }
    }

    public static class Stamped {
        @ServerTimestamp
        public Date created;
        public String name;
    }

    public static class BadStampField {
        @ServerTimestamp
        public String created;
    }

    public static class BadStampGetter {
        @ServerTimestamp
        public String getCreated() {
            return "x";
        }
    }

    public static class GoodStampGetter {
        @ServerTimestamp
        public Timestamp getCreated() {
            return null;
        }
    }

    public static class StampedSetter {
        public Date when;

        @ServerTimestamp
        public void setWhen(Date when) {
            this.when = when;
        }
    }

    public static class CaseConflict {
        public String Foo;

        public String getFoo() {
            return Foo;
        }
    }

    public static class SetterOverloads {
        private String x;

        public String getX() {
            return x;
        }

        public void setX(String x) {
            this.x = x;
        }

        public void setX(Integer x) {
            this.x = String.valueOf(x);
        }
    }

    public static class ThrowingSetter {
        public String getValue() {
            return "v";
        }

        public void setValue(String value) {
            throw new IllegalStateException("setter says no");
        }
    }

    @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "kind")
    @JsonSubTypes({@JsonSubTypes.Type(value = Dog.class, name = "dog"), @JsonSubTypes.Type(value = Cat.class, name = "cat")})
    public static class Animal {
        public String kind;
        public String name;
    }

    public static class Dog extends Animal {
        public boolean barks;
    }

    public static class Cat extends Animal {
        public int lives;
    }

    @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "kind")
    public static class UnmappedBase {
        public String kind;
        public String name;
    }

    private static <T> T read(Object value, Class<T> type) {
        return NamingStrategyClassMapper.convertToCustomClass(value, type, null);
    }

    private static Map<String, Object> map(Object... keyValues) {
        final Map<String, Object> result = new HashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            result.put((String) keyValues[i], keyValues[i + 1]);
        }
        return result;
    }

    // ---- serialization ----------------------------------------------------------------------------------------

    @Test
    void serializesStandardTypesAndKeepsFirestoreValueTypesUntouched() {
        final Date date = new Date(1_000L);
        final Timestamp timestamp = Timestamp.ofTimeSecondsAndNanos(5, 6);
        final GeoPoint geoPoint = new GeoPoint(1.5, 2.5);
        final Blob blob = Blob.fromBytes(new byte[]{1, 2});

        assertThat(NamingStrategyClassMapper.serialize(null)).isNull();
        assertThat(NamingStrategyClassMapper.serialize(7)).isEqualTo(7);
        assertThat(NamingStrategyClassMapper.serialize(7L)).isEqualTo(7L);
        assertThat(NamingStrategyClassMapper.serialize(1.5d)).isEqualTo(1.5d);
        assertThat(NamingStrategyClassMapper.serialize(2.5f)).isEqualTo(2.5f);
        assertThat(NamingStrategyClassMapper.serialize("s")).isEqualTo("s");
        assertThat(NamingStrategyClassMapper.serialize(true)).isEqualTo(true);
        assertThat(NamingStrategyClassMapper.serialize(new BigDecimal("1.50"))).isEqualTo("1.50");
        assertThat(NamingStrategyClassMapper.serialize(date)).isSameAs(date);
        assertThat(NamingStrategyClassMapper.serialize(timestamp)).isSameAs(timestamp);
        assertThat(NamingStrategyClassMapper.serialize(geoPoint)).isSameAs(geoPoint);
        assertThat(NamingStrategyClassMapper.serialize(blob)).isSameAs(blob);
        assertThat(NamingStrategyClassMapper.serialize(FieldValue.delete())).isEqualTo(FieldValue.delete());
    }

    @Test
    void serializesEnumsMapsAndListsRecursively() {
        assertThat(NamingStrategyClassMapper.serialize(Color.RED)).isEqualTo("RED");
        assertThat(NamingStrategyClassMapper.serialize(Color.GREEN)).isEqualTo("dark-green");

        final Map<String, Object> input = map("list", java.util.Arrays.asList(1, "two", Color.GREEN), "nested", map("k", 2L));
        assertThat(NamingStrategyClassMapper.convertToPlainJavaTypes(input))
                .containsOnlyKeys("list", "nested")
                .containsEntry("list", java.util.Arrays.asList(1, "two", "dark-green"))
                .containsEntry("nested", map("k", 2L));
    }

    @Test
    void serializesABeanThroughItsPublicPropertiesOnly() {
        final WithAccessors bean = new WithAccessors();
        bean.setName("n");
        bean.setIgnoredFromWire(4);

        assertThat(NamingStrategyClassMapper.serialize(bean)).isEqualTo(map(
                "name", "n", "active", true, "ignoredFromWire", 4, "renamed", "o"));
    }

    @Test
    void serializationRejectsUnsupportedValuesWithTheFieldPath() {
        assertThatThrownBy(() -> NamingStrategyClassMapper.serialize((short) 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Could not serialize object. Numbers of type Short are not supported, "
                        + "please use an int, long, float, double or BigDecimal");
        assertThatThrownBy(() -> NamingStrategyClassMapper.serialize('c'))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Could not serialize object. Characters are not supported, please use Strings");
        assertThatThrownBy(() -> NamingStrategyClassMapper.serialize(new HashSet<>(Collections.singleton("a"))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Could not serialize object. Serializing Collections is not supported, please use Lists instead");
        assertThatThrownBy(() -> NamingStrategyClassMapper.serialize(new String[]{"a"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Could not serialize object. Serializing Arrays is not supported, please use Lists instead");
        final Map<Object, Object> badKeys = new HashMap<>();
        badKeys.put(1, "a");
        assertThatThrownBy(() -> NamingStrategyClassMapper.serialize(badKeys))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Could not serialize object. Maps with non-string keys are not supported");
        assertThatThrownBy(() -> NamingStrategyClassMapper.serialize(map("a", map("b", java.util.Arrays.asList("x", (short) 2)))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Numbers of type Short are not supported")
                .hasMessageEndingWith("(found in field 'a.b.[1]')");
    }

    @Test
    void serializationGivesUpOnObjectCycles() {
        final List<Object> cycle = new ArrayList<>();
        cycle.add(cycle);

        assertThatThrownBy(() -> NamingStrategyClassMapper.serialize(cycle))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Exceeded maximum depth of 500, which likely indicates there's an object cycle");
    }

    @Test
    void serverTimestampPropertiesAreReplacedBySentinelWhenNull() {
        final Stamped stamped = new Stamped();
        stamped.name = "n";

        final Object serialized = NamingStrategyClassMapper.serialize(stamped);

        assertThat(serialized).isInstanceOf(Map.class);
        @SuppressWarnings("unchecked")
        final Map<String, Object> values = (Map<String, Object>) serialized;
        assertThat(values).containsOnlyKeys("created", "name");
        assertThat(values.get("created")).isEqualTo(FieldValue.serverTimestamp());
        assertThat(values.get("name")).isEqualTo("n");

        stamped.created = new Date(5L);
        assertThat(((Map<?, ?>) NamingStrategyClassMapper.serialize(stamped)).get("created")).isEqualTo(new Date(5L));
    }

    @Test
    void documentIdPropertiesAreSkippedOnSerialization() {
        final WithDocumentId bean = new WithDocumentId();
        bean.id = "abc";
        bean.title = "t";

        assertThat(NamingStrategyClassMapper.serialize(bean)).isEqualTo(map("title", "t"));
    }

    // ---- deserialization of scalars -----------------------------------------------------------------------------

    @Test
    void deserializesEverySupportedScalarType() {
        final Date date = new Date(86_400_000L * 3);
        final Timestamp timestamp = Timestamp.ofTimeSecondsAndNanos(86_400L * 3, 0);
        final GeoPoint geoPoint = new GeoPoint(1.5, 2.5);
        final Blob blob = Blob.fromBytes(new byte[]{9});
        final Map<String, Object> values = new HashMap<>();
        values.put("primitiveInt", 5L);
        values.put("boxedInt", 6);
        values.put("primitiveLong", 7);
        values.put("boxedLong", 8.0d);
        values.put("primitiveDouble", 9L);
        values.put("primitiveFloat", 1.25d);
        values.put("decimal", "12.340");
        values.put("flag", true);
        values.put("text", "hello");
        values.put("date", timestamp);
        values.put("localDate", date);
        values.put("localDateTime", timestamp);
        values.put("timestamp", date);
        values.put("geoPoint", geoPoint);
        values.put("blob", blob);
        values.put("color", "dark-green");
        values.put("anything", map("a", 1));

        final Scalars scalars = read(values, Scalars.class);

        assertThat(scalars.primitiveInt).isEqualTo(5);
        assertThat(scalars.boxedInt).isEqualTo(6);
        assertThat(scalars.primitiveLong).isEqualTo(7L);
        assertThat(scalars.boxedLong).isEqualTo(8L);
        assertThat(scalars.primitiveDouble).isEqualTo(9.0d);
        assertThat(scalars.primitiveFloat).isEqualTo(1.25f);
        assertThat(scalars.decimal).isEqualTo(new BigDecimal("12.340"));
        assertThat(scalars.flag).isTrue();
        assertThat(scalars.text).isEqualTo("hello");
        assertThat(scalars.date).isEqualTo(date);
        assertThat(scalars.localDate).isEqualTo(LocalDate.of(1970, 1, 4));
        assertThat(scalars.localDateTime).isEqualTo(LocalDateTime.of(1970, 1, 4, 0, 0));
        assertThat(scalars.timestamp).isEqualTo(Timestamp.of(date));
        assertThat(scalars.geoPoint).isSameAs(geoPoint);
        assertThat(scalars.blob).isSameAs(blob);
        assertThat(scalars.color).isEqualTo(Color.GREEN);
        assertThat(scalars.anything).isEqualTo(map("a", 1));
    }

    @Test
    void convertsBetweenNumberTypesAndBigDecimalSources() {
        final Map<String, Object> values = new HashMap<>();
        values.put("decimal", 3);
        assertThat(read(values, Scalars.class).decimal).isEqualTo(BigDecimal.valueOf(3));
        values.put("decimal", 4L);
        assertThat(read(values, Scalars.class).decimal).isEqualTo(BigDecimal.valueOf(4L));
        values.put("decimal", 2.5d);
        assertThat(read(values, Scalars.class).decimal).isEqualTo(BigDecimal.valueOf(2.5d));
        values.put("decimal", new BigDecimal("7.5"));
        assertThat(read(values, Scalars.class).decimal).isEqualTo(new BigDecimal("7.5"));
        values.clear();
        values.put("primitiveDouble", 3);
        values.put("primitiveInt", 4.0d);
        values.put("primitiveLong", 5);
        assertThat(read(values, Scalars.class).primitiveDouble).isEqualTo(3.0d);
        assertThat(read(values, Scalars.class).primitiveInt).isEqualTo(4);
        assertThat(read(values, Scalars.class).primitiveLong).isEqualTo(5L);
    }

    @Test
    void scalarConversionFailuresNameTheFieldAndTheOffendingType() {
        assertDeserializeFails(map("primitiveInt", "x"), Scalars.class,
                "Failed to convert a value of type java.lang.String to int (found in field 'primitiveInt')");
        assertDeserializeFails(map("primitiveInt", 3_000_000_000L), Scalars.class,
                "Numeric value out of 32-bit integer range: 3.0E9. Did you mean to use a long or double instead of an int?");
        assertDeserializeFails(map("primitiveLong", "x"), Scalars.class,
                "Failed to convert a value of type java.lang.String to long");
        assertDeserializeFails(map("primitiveLong", 1e30d), Scalars.class,
                "Numeric value out of 64-bit long range: 1.0E30. Did you mean to use a double instead of a long?");
        assertDeserializeFails(map("primitiveDouble", "x"), Scalars.class,
                "Failed to convert a value of type java.lang.String to double");
        assertDeserializeFails(map("primitiveDouble", 9_007_199_254_740_993L), Scalars.class,
                "Loss of precision while converting number to double: 9007199254740993. Did you mean to use a 64-bit long instead?");
        assertDeserializeFails(map("decimal", true), Scalars.class,
                "Failed to convert a value of type java.lang.Boolean to BigDecimal");
        assertDeserializeFails(map("flag", "yes"), Scalars.class,
                "Failed to convert value of type java.lang.String to boolean");
        assertDeserializeFails(map("text", 1), Scalars.class,
                "Failed to convert value of type java.lang.Integer to String");
        assertDeserializeFails(map("date", "x"), Scalars.class,
                "Failed to convert value of type java.lang.String to Date");
        assertDeserializeFails(map("localDate", "x"), Scalars.class,
                "Failed to convert value of type java.lang.String to Date");
        assertDeserializeFails(map("localDateTime", "x"), Scalars.class,
                "Failed to convert value of type java.lang.String to Date");
        assertDeserializeFails(map("timestamp", "x"), Scalars.class,
                "Failed to convert value of type java.lang.String to Timestamp");
        assertDeserializeFails(map("blob", "x"), Scalars.class,
                "Failed to convert value of type java.lang.String to Blob");
        assertDeserializeFails(map("geoPoint", "x"), Scalars.class,
                "Failed to convert value of type java.lang.String to GeoPoint");
        assertDeserializeFails(map("color", "BLUE"), Scalars.class,
                "Could not find enum value of " + Color.class.getName() + " for value \"BLUE\"");
        assertDeserializeFails(map("color", 4), Scalars.class,
                "Expected a String while deserializing to enum class " + Color.class.getName() + " but got a class java.lang.Integer");
    }

    @Test
    void longMaxValueIsRejectedWhenReadAsDouble() {
        assertDeserializeFails(map("primitiveDouble", Long.MAX_VALUE), Scalars.class,
                "Loss of precision while converting number to double: 9223372036854775807. Did you mean to use a 64-bit long instead?");
    }

    @Test
    void longMinValueIsAcceptedWhenReadAsDouble() {
        assertThat(read(map("primitiveDouble", Long.MIN_VALUE), Scalars.class).primitiveDouble)
                .isEqualTo(-9.223372036854775808E18d);
    }

    @Test
    void unsupportedTargetTypesAreRejected() {
        assertDeserializeFails(map("value", 1), ShortHolder.class, "Deserializing values to short is not supported");
        assertDeserializeFails(map("value", "c"), CharHolder.class, "Deserializing values to char is not supported");
        assertDeserializeFails(map("values", java.util.Arrays.asList("a")), ArrayHolder.class,
                "Converting to Arrays is not supported, please use Lists instead");
        assertDeserializeFails(map("values", java.util.Arrays.asList("a")), GenericArrayHolder.class,
                "Generic Arrays are not supported, please use Lists instead");
        assertDeserializeFails(map("rawBox", map("value", "a")), RawBoxHolder.class,
                "Class " + Box.class.getName() + " has generic type parameters, please use GenericTypeIndicator instead");
        assertDeserializeFails(map("values", java.util.Arrays.asList("a")), SetHolder.class,
                "Collections are not supported, please use Lists instead");
        assertDeserializeFails(map("values", map("a", "b")), IntKeyMapHolder.class,
                "Only Maps with string keys are supported, but found Map with key type class java.lang.Integer");
        assertDeserializeFails(map("values", java.util.Arrays.asList(1)), LowerBoundHolder.class,
                "Generic lower-bounded wildcard types are not supported");
    }

    @Test
    void numberElementsAreReadAsStored() {
        assertThat(read(map("values", java.util.Arrays.asList(1L, 2.5d)), NumberHolder.class).values)
                .isEqualTo(java.util.Arrays.asList(1L, 2.5d));
    }

    @Test
    void numberFieldIsReadAsStored() {
        assertThat(read(map("value", 7L), PlainNumberHolder.class).value).isEqualTo(7L);
    }

    @Test
    void nonNumberIntoNumberIsRejected() {
        assertDeserializeFails(map("value", "x"), PlainNumberHolder.class,
                "Failed to convert value of type java.lang.String to Number");
    }

    // ---- deserialization of containers and beans ----------------------------------------------------------------

    @Test
    void deserializesListsMapsAndNestedBeans() {
        final Map<String, Object> inner = map("label", "l", "amount", 3L);
        final Map<String, Object> values = new HashMap<>();
        values.put("names", java.util.Arrays.asList("a", "b"));
        values.put("arrayList", java.util.Arrays.asList("c"));
        values.put("linkedList", java.util.Arrays.asList(1L, 2L));
        values.put("counts", map("x", 1L));
        values.put("linkedMap", map("k", "v"));
        values.put("inners", java.util.Arrays.asList(inner, inner));
        values.put("innerByKey", map("one", inner));
        values.put("wildcardNumbers", java.util.Arrays.asList(1L, 2L));
        values.put("inner", inner);

        final Containers containers = read(values, Containers.class);

        assertThat(containers.names).isEqualTo(java.util.Arrays.asList("a", "b"));
        assertThat(containers.arrayList).isExactlyInstanceOf(ArrayList.class).containsExactly("c");
        assertThat(containers.linkedList).isExactlyInstanceOf(LinkedList.class).containsExactly(1, 2);
        assertThat(containers.counts).isEqualTo(map("x", 1L));
        assertThat(containers.linkedMap).isExactlyInstanceOf(LinkedHashMap.class).containsEntry("k", "v");
        assertThat(containers.inners).hasSize(2).allSatisfy(i -> {
            assertThat(i.label).isEqualTo("l");
            assertThat(i.amount).isEqualTo(3L);
        });
        assertThat(containers.innerByKey.get("one").label).isEqualTo("l");
        assertThat(containers.wildcardNumbers).isEqualTo(java.util.Arrays.asList(1L, 2L));
        assertThat(containers.inner.amount).isEqualTo(3L);
    }

    @Test
    void containerMismatchesAreReportedWithTheElementPath() {
        assertDeserializeFails(map("names", "notAList"), Containers.class,
                "Expected a List, but got a class java.lang.String (found in field 'names')");
        assertDeserializeFails(map("counts", "notAMap"), Containers.class,
                "Expected a Map while deserializing, but got a class java.lang.String");
        assertDeserializeFails(map("inner", "notAMap"), Containers.class,
                "Can't convert object of type java.lang.String to type " + Inner.class.getName());
        assertDeserializeFails(map("inners", java.util.Arrays.asList(map("label", "ok"), map("amount", "bad"))), Containers.class,
                "Failed to convert a value of type java.lang.String to long (found in field 'inners.[1].amount')");
    }

    @Test
    void resolvesTypeVariablesFromTheDeclaringField() {
        final BoxHolder holder = read(map("box", map("value", "boxed")), BoxHolder.class);

        assertThat(holder.box.value).isEqualTo("boxed");
    }

    @Test
    void nullsStayNullAtEveryLevel() {
        final Map<String, Object> values = new HashMap<>();
        values.put("names", null);
        values.put("inner", null);
        final Containers containers = read(values, Containers.class);

        assertThat(containers.names).isNull();
        assertThat(containers.inner).isNull();
        assertThat(read(null, Inner.class)).isNull();
    }

    @Test
    void deserializesBeansWithAccessorsAndRenamedProperties() {
        final WithAccessors bean = read(map("name", "n", "ignoredFromWire", 3L, "renamed", "r"), WithAccessors.class);

        assertThat(bean.getName()).isEqualTo("r");
        assertThat(bean.getIgnoredFromWire()).isEqualTo(3);
    }

    @Test
    void unknownPropertiesAreIgnoredByDefaultAndRejectedWhenAsked() {
        assertThat(read(map("known", "k", "extra", 1), Tolerant.class).known).isEqualTo("k");
        assertThat(read(map("known", "k", "extra", 1), Lenient.class).known).isEqualTo("k");
        assertDeserializeFails(map("known", "k", "extra", 1), Strict.class,
                "No setter/field for extra found on class " + Strict.class.getName());
        assertDeserializeFails(map("KNOWN", "k"), Strict.class,
                "No setter/field for KNOWN found on class " + Strict.class.getName() + " (fields/setters are case sensitive!)");
    }

    @Test
    void unknownPropertyWarningEscapesLineBreaks() {
        var records = new ArrayList<LogRecord>();
        Handler handler = new Handler() {
            @Override
            public void publish(LogRecord record) {
                records.add(record);
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        };
        Logger logger = Logger.getLogger(NamingStrategyClassMapper.class.getName());
        logger.addHandler(handler);
        try {
            NamingStrategyClassMapper.convertToCustomClass(
                    Map.of("known", "k", "evil\r\nFORGED", "x"), Plain.class, null);
        } finally {
            logger.removeHandler(handler);
        }

        assertThat(records).hasSize(1);
        String msg = records.get(0).getMessage();
        assertThat(msg).doesNotContain("\n").doesNotContain("\r");
        assertThat(msg).contains("evil\\r\\nFORGED");
    }

    @Test
    void aClassWithoutANoArgumentConstructorFailsOnlyWhenRead() {
        assertDeserializeFails(map("child", map("value", 1)), NoDefaultHolder.class,
                "Class " + NoDefaultConstructor.class.getName() + " does not define a no-argument constructor");
    }

    @Test
    void settersThatThrowAreWrapped() {
        assertThatThrownBy(() -> read(map("value", "x"), ThrowingSetter.class))
                .isInstanceOf(RuntimeException.class)
                .hasCauseInstanceOf(java.lang.reflect.InvocationTargetException.class)
                .hasRootCauseMessage("setter says no");
    }

    @Test
    void choosesTheSubtypeNamedByTheJsonTypeInfoProperty() {
        final Animal dog = read(map("kind", "dog", "name", "rex", "barks", true), Animal.class);
        final Animal cat = read(map("kind", "cat", "name", "tom", "lives", 9L), Animal.class);
        final Animal unknown = read(map("kind", "fish", "name", "nemo"), Animal.class);

        assertThat(dog).isExactlyInstanceOf(Dog.class);
        assertThat(((Dog) dog).barks).isTrue();
        assertThat(dog.name).isEqualTo("rex");
        assertThat(cat).isExactlyInstanceOf(Cat.class);
        assertThat(((Cat) cat).lives).isEqualTo(9);
        assertThat(unknown).isExactlyInstanceOf(Animal.class);
        assertThat(unknown.name).isEqualTo("nemo");
        assertThat(read(map("kind", "dog"), UnmappedBase.class)).isExactlyInstanceOf(UnmappedBase.class);
    }

    // ---- bean declaration rules ---------------------------------------------------------------------------------

    @Test
    void invalidBeanDeclarationsAreRejectedWhenTheMapperIsBuilt() {
        assertThatThrownBy(() -> NamingStrategyClassMapper.serialize(new NoProperties()))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("No properties to serialize found on class " + NoProperties.class.getName());
        assertThatThrownBy(() -> NamingStrategyClassMapper.serialize(new BadDocumentIdField()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Field is annotated with @DocumentId but is class java.lang.Integer instead of String or DocumentReference.");
        assertThatThrownBy(() -> NamingStrategyClassMapper.serialize(new BadDocumentIdGetter()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Method is annotated with @DocumentId but returns class java.lang.Integer instead of String or DocumentReference.");
        assertThatThrownBy(() -> NamingStrategyClassMapper.serialize(new BadDocumentIdSetter()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Method is annotated with @DocumentId but accepts class java.lang.Integer instead of String or DocumentReference.");
        assertThatThrownBy(() -> NamingStrategyClassMapper.serialize(new BadStampField()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Field created is annotated with @ServerTimestamp but is class java.lang.String instead of Date or Timestamp.");
        assertThatThrownBy(() -> NamingStrategyClassMapper.serialize(new BadStampGetter()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Method getCreated is annotated with @ServerTimestamp but returns class java.lang.String instead of Date or Timestamp.");
        assertThatThrownBy(() -> NamingStrategyClassMapper.serialize(new StampedSetter()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Method setWhen is annotated with @ServerTimestamp but should not be");
        assertThatThrownBy(() -> NamingStrategyClassMapper.serialize(new CaseConflict()))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Found two getters or fields with conflicting case sensitivity for property: foo");
        assertThatThrownBy(() -> NamingStrategyClassMapper.serialize(new SetterOverloads()))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Class " + SetterOverloads.class.getName() + " has multiple setter overloads with name setX");
    }

    @Test
    void serverTimestampOnAGetterIsAccepted() {
        assertThat(NamingStrategyClassMapper.serialize(new GoodStampGetter()))
                .isEqualTo(map("created", FieldValue.serverTimestamp()));
    }

    private static void assertDeserializeFails(final Object values, final Class<?> type, final String messageFragment) {
        assertThatThrownBy(() -> read(values, type))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining(messageFragment);
    }
}
