package io.github.bgizdov.firestore.mapper.util;

import io.github.bgizdov.firestore.mapper.convert.Convert;
import io.github.bgizdov.firestore.mapper.entity.CreateTime;
import io.github.bgizdov.firestore.mapper.entity.Entity;
import io.github.bgizdov.firestore.mapper.entity.EntityDeclarationException;
import io.github.bgizdov.firestore.mapper.entity.Id;
import io.github.bgizdov.firestore.mapper.entity.IdReference;
import io.github.bgizdov.firestore.mapper.entity.Parent;
import io.github.bgizdov.firestore.mapper.entity.Temporal;
import io.github.bgizdov.firestore.mapper.entity.TemporalType;
import io.github.bgizdov.firestore.mapper.entity.Transient;
import io.github.bgizdov.firestore.mapper.entity.UpdateTime;
import io.github.bgizdov.firestore.mapper.entity.Version;
import io.github.bgizdov.firestore.mapper.it.entity.Money;
import io.github.bgizdov.firestore.mapper.it.entity.MoneyConverter;
import lombok.Data;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Calendar;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Pins the write-side {@link BeanMapper}: how annotated fields turn into metadata and values, and how
 * declaration mistakes and unknown properties are reported.
 */
class BeanMapperTest {

    public enum Status {
        ACTIVE, RETIRED
    }

    @Data
    public static class Annotated {
        @Id
        private String id;
        @CreateTime
        private Date created;
        @UpdateTime
        private Date updated;
        @Temporal(TemporalType.DATE)
        private Date day;
        @Temporal(TemporalType.LOCAL_DATE)
        private LocalDate localDay;
        @Temporal(TemporalType.LOCAL_DATE_TIME)
        private LocalDateTime localMoment;
        @Transient
        private String skipped;
        private transient String javaTransient;
        private Status status;
        private String name;
        @IdReference(collection = "others")
        private String otherId;
        @Parent(collection = "parents")
        private String parentId;
    }

    @Data
    public static class Plain {
        private String name;
        private boolean active;
    }

    @Data
    public static class Unrelated {
        private String name;
    }

    @Data
    public static class DoubleId {
        @Id
        private String a;
        @Id
        private String b;
    }

    @Data
    public static class DoubleParent {
        @Parent(collection = "x")
        private String a;
        @Parent(collection = "y")
        private String b;
    }

    @Data
    public static class BareParent {
        @Parent
        private String a;
    }

    @Data
    public static class DoubleCreateTime {
        @CreateTime
        private Date a;
        @CreateTime
        private Date b;
    }

    @Data
    public static class DoubleUpdateTime {
        @UpdateTime
        private Date a;
        @UpdateTime
        private Date b;
    }

    @Data
    public static class BareIdReference {
        @IdReference
        private String a;
    }

    @Entity("notes")
    public record Note(@Id String id, String name, @CreateTime Date created, @UpdateTime LocalDateTime updated,
                       @Temporal(TemporalType.DATE) Date day, @Transient String scratch, Status status,
                       @Parent(collection = "parents") String parentId, @IdReference(collection = "others") String otherId,
                       @Convert(MoneyConverter.class) Money price, int stars, @Version Instant version) {
    }

    @Entity("two_ids")
    public record TwoIds(@Id String a, @Id String b) {
    }

    @Test
    void reportsTheAnnotatedIdAndAuditProperties() {
        final BeanMapper<Annotated> mapper = ClassMapper.getBeanMapper(Annotated.class);

        assertThat(mapper.getId()).contains("id");
        assertThat(mapper.getCreateTime()).contains("created");
        assertThat(mapper.getUpdateTime()).contains("updated");
        final BeanMapper<Plain> plain = ClassMapper.getBeanMapper(Plain.class);
        assertThat(plain.getId()).isEmpty();
        assertThat(plain.getCreateTime()).isEmpty();
        assertThat(plain.getUpdateTime()).isEmpty();
    }

    @Test
    void serializesTemporalsAndSkipsTransientProperties() {
        final Annotated bean = new Annotated();
        bean.setId("i-1");
        bean.setDay(new GregorianCalendar(2020, Calendar.MARCH, 15, 13, 45, 59).getTime());
        bean.setLocalDay(LocalDate.of(2020, 3, 15));
        bean.setLocalMoment(LocalDateTime.of(2020, 3, 15, 13, 45, 59));
        bean.setSkipped("never stored");
        bean.setJavaTransient("never stored either");
        bean.setStatus(Status.RETIRED);
        bean.setName("n");

        final Map<String, Object> serialized = ClassMapper.getBeanMapper(Annotated.class).serialize(bean, PropertyNamingStrategies.NONE);

        final Map<String, Object> expected = new HashMap<>();
        expected.put("id", "i-1");
        expected.put("created", null);
        expected.put("updated", null);
        expected.put("day", new GregorianCalendar(2020, Calendar.MARCH, 15, 0, 0, 0).getTime());
        expected.put("localDay", new Date(1_584_230_400_000L));
        expected.put("localMoment", new Date(1_584_230_400_000L + (13 * 3600 + 45 * 60 + 59) * 1000L));
        expected.put("status", "RETIRED");
        expected.put("name", "n");
        expected.put("otherId", null);
        expected.put("parentId", null);
        assertThat(serialized).isEqualTo(expected);
    }

    @Test
    void serializesNullTemporalsAsNull() {
        final Annotated bean = new Annotated();
        bean.setId("i-1");

        final Map<String, Object> serialized = ClassMapper.getBeanMapper(Annotated.class).serialize(bean, PropertyNamingStrategies.NONE);

        assertThat(serialized)
            .containsEntry("day", null)
            .containsEntry("localDay", null)
            .containsEntry("localMoment", null);
    }

    @Test
    void refusesToSerializeAnObjectOfAnUnrelatedClass() {
        @SuppressWarnings({"unchecked", "rawtypes"})
        final BeanMapper<Object> mapper = (BeanMapper) ClassMapper.getBeanMapper(Plain.class);

        assertThatThrownBy(() -> mapper.serialize(new Unrelated(), PropertyNamingStrategies.NONE))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Can't serialize object of class " + Unrelated.class
                        + " with BeanMapper for class " + Plain.class);
    }

    @Test
    void setsAndGetsValuesThroughSettersGettersAndFields() {
        final BeanMapper<Annotated> mapper = ClassMapper.getBeanMapper(Annotated.class);
        final Annotated bean = new Annotated();
        final Date created = new Date(42L);
        final Date moment = new GregorianCalendar(2020, Calendar.MARCH, 15, 13, 45, 59).getTime();

        mapper.setValue(bean, "name", "n");
        mapper.setValue(bean, "status", "ACTIVE");
        mapper.setValue(bean, "created", created);
        mapper.setValue(bean, "day", moment);

        assertThat(bean.getName()).isEqualTo("n");
        assertThat(bean.getStatus()).isEqualTo(Status.ACTIVE);
        assertThat(bean.getCreated()).isEqualTo(created);
        assertThat(bean.getDay()).isEqualTo(new GregorianCalendar(2020, Calendar.MARCH, 15, 0, 0, 0).getTime());
        assertThat(mapper.getValue(bean, "name")).isEqualTo("n");
        assertThat(mapper.getValue(bean, "status")).isEqualTo(Status.ACTIVE);
    }

    @Test
    void anUnknownPropertyIsRejectedForReadingAndWriting() {
        final BeanMapper<Plain> mapper = ClassMapper.getBeanMapper(Plain.class);
        final Plain bean = new Plain();

        assertThatThrownBy(() -> mapper.setValue(bean, "nope", 1))
                .isInstanceOf(EntityDeclarationException.class)
                .hasMessage("No setter/field for nope found on class " + Plain.class.getName());
        assertThatThrownBy(() -> mapper.getValue(bean, "NAME"))
                .isInstanceOf(EntityDeclarationException.class)
                .hasMessage("No setter/field for NAME found on class " + Plain.class.getName()
                        + " (fields/setters are case sensitive!)");
    }

    @Test
    void declarationMistakesAreRejectedWhenTheMapperIsBuilt() {
        assertThatThrownBy(() -> new BeanMapper<>(DoubleId.class))
                .isInstanceOf(EntityDeclarationException.class)
                .hasMessage("Multiple @Id mapping found or class: " + DoubleId.class.getName());
        assertThatThrownBy(() -> new BeanMapper<>(DoubleParent.class))
                .isInstanceOf(EntityDeclarationException.class)
                .hasMessage("Multiple @Parent mapping found or class: " + DoubleParent.class.getName());
        assertThatThrownBy(() -> new BeanMapper<>(BareParent.class))
                .isInstanceOf(EntityDeclarationException.class)
                .hasMessage("Parent is missing either value/collection for field: a");
        assertThatThrownBy(() -> new BeanMapper<>(DoubleCreateTime.class))
                .isInstanceOf(EntityDeclarationException.class)
                .hasMessage("Multiple @CreateTime mapping found or class: " + DoubleCreateTime.class.getName());
        assertThatThrownBy(() -> new BeanMapper<>(DoubleUpdateTime.class))
                .isInstanceOf(EntityDeclarationException.class)
                .hasMessage("Multiple @UpdateTime mapping found or class: " + DoubleUpdateTime.class.getName());
        assertThatThrownBy(() -> new BeanMapper<>(BareIdReference.class))
                .isInstanceOf(EntityDeclarationException.class)
                .hasMessage("Parent is missing either value/collection for field: a");
    }

    @Test
    void storedNamesUseTheStrategyEachCallIsGiven() {
        final BeanMapper<Annotated> mapper = ClassMapper.getBeanMapper(Annotated.class);

        assertThat(mapper.storedName("localMoment", PropertyNamingStrategies.SNAKE_CASE)).isEqualTo("local_moment");
        assertThat(mapper.storedName("localMoment", PropertyNamingStrategies.NONE)).isEqualTo("localMoment");
    }

    @Test
    void oneMapperSerializesUnderEitherStrategy() {
        final BeanMapper<Annotated> mapper = ClassMapper.getBeanMapper(Annotated.class);
        final Annotated bean = new Annotated();
        bean.setId("i-1");
        bean.setOtherId("o-1");

        assertThat(mapper.serialize(bean, PropertyNamingStrategies.SNAKE_CASE))
            .containsEntry("other_id", "o-1").doesNotContainKey("otherId");
        assertThat(mapper.serialize(bean, PropertyNamingStrategies.NONE))
            .containsEntry("otherId", "o-1").doesNotContainKey("other_id");
        assertThat(mapper.serialize(bean, PropertyNamingStrategies.SNAKE_CASE))
            .containsEntry("other_id", "o-1");
    }

    private static Note note() {
        return new Note("n-1", "first", null, null,
                new GregorianCalendar(2020, Calendar.MARCH, 15, 13, 45, 59).getTime(), "never stored", Status.RETIRED,
                "p-1", "o-1", new Money(250, "EUR"), 4, Instant.ofEpochSecond(7));
    }

    @Test
    void recordComponentsAreThePropertiesAndTheirFieldsCarryTheAnnotations() {
        final BeanMapper<Note> mapper = ClassMapper.getBeanMapper(Note.class);

        assertThat(mapper.isRecord()).isTrue();
        assertThat(mapper.getId()).contains("id");
        assertThat(mapper.getCreateTime()).contains("created");
        assertThat(mapper.getUpdateTime()).contains("updated");
        assertThat(mapper.getVersion()).contains("version");
        assertThat(mapper.getParent()).containsOnlyKeys("parentId");
        assertThat(mapper.getIdReferences()).containsOnlyKeys("otherId");
        assertThat(mapper.getTransients()).containsExactly("scratch");
        assertThat(mapper.getSetters()).isEmpty();
        assertThat(mapper.getConstructor().getParameterCount()).isEqualTo(Note.class.getRecordComponents().length);
        assertThat(mapper.hasProperty("name")).isTrue();
        assertThat(mapper.hasProperty("scratch")).isFalse();
        assertThat(mapper.hasProperty("version")).isFalse();
        assertThat(ClassMapper.getBeanMapper(Plain.class).isRecord()).isFalse();
    }

    @Test
    void aRecordIsSerializedFromItsAccessorsLikeAClass() {
        final Map<String, Object> serialized = ClassMapper.getBeanMapper(Note.class).serialize(note(), PropertyNamingStrategies.SNAKE_CASE);

        final Map<String, Object> expected = new HashMap<>();
        expected.put("id", "n-1");
        expected.put("name", "first");
        expected.put("created", null);
        expected.put("updated", null);
        expected.put("day", new GregorianCalendar(2020, Calendar.MARCH, 15, 0, 0, 0).getTime());
        expected.put("status", "RETIRED");
        expected.put("parent_id", "p-1");
        expected.put("other_id", "o-1");
        expected.put("price", "EUR:250");
        expected.put("stars", 4);
        assertThat(serialized).isEqualTo(expected);
    }

    @Test
    void valuesOfARecordAreReadThroughItsAccessors() {
        final BeanMapper<Note> mapper = ClassMapper.getBeanMapper(Note.class);

        assertThat(mapper.getValue(note(), "name")).isEqualTo("first");
        assertThat(mapper.getValue(note(), "stars")).isEqualTo(4);
        assertThat(mapper.getVersionValue(note())).contains(com.google.cloud.Timestamp.ofTimeSecondsAndNanos(7, 0));
    }

    @Test
    void withGivesANewRecordAndLeavesTheOriginalAlone() {
        final BeanMapper<Note> mapper = ClassMapper.getBeanMapper(Note.class);
        final Note original = note();
        final Date created = new Date(42L);

        final Note copy = mapper.with(original, Map.of("id", "n-2", "created", created));

        assertThat(copy).isNotSameAs(original)
            .isEqualTo(new Note("n-2", "first", created, null, original.day(), "never stored", Status.RETIRED,
                "p-1", "o-1", new Money(250, "EUR"), 4, Instant.ofEpochSecond(7)));
        assertThat(original).isEqualTo(note());
        assertThat(mapper.with(original, Map.of())).isEqualTo(original);
    }

    @Test
    void withSetsAClassInPlaceAndReturnsIt() {
        final BeanMapper<Annotated> mapper = ClassMapper.getBeanMapper(Annotated.class);
        final Annotated bean = new Annotated();

        final Annotated result = mapper.with(bean, Map.of("id", "i-1", "name", "n"));

        assertThat(result).isSameAs(bean);
        assertThat(bean.getId()).isEqualTo("i-1");
        assertThat(bean.getName()).isEqualTo("n");
    }

    @Test
    void withRejectsAPropertyTheRecordDoesNotHave() {
        final BeanMapper<Note> mapper = ClassMapper.getBeanMapper(Note.class);

        assertThatThrownBy(() -> mapper.with(note(), Map.of("nope", 1)))
                .isInstanceOf(EntityDeclarationException.class)
                .hasMessage("No component nope found on record " + Note.class.getName());
    }

    @Test
    void aRecordCannotBeChangedInPlace() {
        final BeanMapper<Note> mapper = ClassMapper.getBeanMapper(Note.class);

        assertThatThrownBy(() -> mapper.setValue(note(), "name", "other"))
                .isInstanceOf(UnsupportedOperationException.class)
                .hasMessage("record entities are immutable");
        assertThatThrownBy(() -> mapper.setVersion(note(), com.google.cloud.Timestamp.ofTimeSecondsAndNanos(8, 0)))
                .isInstanceOf(UnsupportedOperationException.class)
                .hasMessage("record entities are immutable");
    }

    @Test
    void declarationMistakesOnARecordAreRejectedLikeOnAClass() {
        assertThatThrownBy(() -> new BeanMapper<>(TwoIds.class))
                .isInstanceOf(EntityDeclarationException.class)
                .hasMessage("Multiple @Id mapping found or class: " + TwoIds.class.getName());
    }

    @Test
    void versionValueHasTheTypeOfTheVersionField() {
        final com.google.cloud.Timestamp t = com.google.cloud.Timestamp.ofTimeSecondsAndNanos(9, 5);

        assertThat(ClassMapper.getBeanMapper(Note.class).versionValue(t)).isEqualTo(Instant.ofEpochSecond(9, 5));
    }
}
