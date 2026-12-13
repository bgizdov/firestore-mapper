package io.github.bgizdov.firestore.mapper.it;

import static io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder.collection;
import static org.assertj.core.api.Assertions.assertThat;

import com.google.cloud.Timestamp;
import io.github.bgizdov.firestore.mapper.it.entity.Audit;
import io.github.bgizdov.firestore.mapper.it.entity.Audit_;
import io.github.bgizdov.firestore.mapper.it.entity.Schedule;
import io.github.bgizdov.firestore.mapper.it.entity.Schedule_;
import io.github.bgizdov.firestore.mapper.metadata.SetAttribute;
import io.github.bgizdov.firestore.mapper.metadata.UpdateAttribute;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.Map;

/**
 * Writes to {@code LocalDate} and {@code LocalDateTime} fields: attribute-based writes store what
 * {@code set(entity)} stores, null temporals stay null, and a null {@code LocalDateTime} create time
 * is stamped by {@code create} and left out by {@code set} instead of failing.
 */
class TemporalWritesIT extends EmulatorTestSupport {

    private static final String SCHEDULE = "schedule/s1";
    private static final LocalDate DAY = LocalDate.of(2020, 3, 15);
    private static final LocalDateTime MOMENT = LocalDateTime.of(2020, 3, 15, 13, 45, 59);
    private static final LocalDate NEW_DAY = LocalDate.of(2021, 7, 1);
    private static final LocalDateTime NEW_MOMENT = LocalDateTime.of(2021, 7, 1, 8, 30, 0);

    private static Timestamp stored(final LocalDate day) {
        return Timestamp.of(Date.from(day.atStartOfDay().toInstant(ZoneOffset.UTC)));
    }

    private static Timestamp stored(final LocalDateTime moment) {
        return Timestamp.of(Date.from(moment.toInstant(ZoneOffset.UTC)));
    }

    private void createSchedule() {
        final Schedule schedule = new Schedule();
        schedule.setId("s1");
        schedule.setDay(DAY);
        schedule.setMoment(MOMENT);
        service.create(schedule);
    }

    private SetAttribute<Schedule> setNewValues() {
        return SetAttribute.<Schedule, String, String>withKeys(Schedule_.id, "s1")
            .set(Schedule_.day, NEW_DAY)
            .set(Schedule_.moment, NEW_MOMENT);
    }

    private UpdateAttribute<Schedule> updateNewValues() {
        return UpdateAttribute.<Schedule, String, String>withKeys(Schedule_.id, "s1")
            .update(Schedule_.day, NEW_DAY)
            .update(Schedule_.moment, NEW_MOMENT);
    }

    private void assertNewValuesStoredAndReadBack() {
        final Map<String, Object> raw = rawDocument(SCHEDULE);
        assertThat(raw.get("day")).isEqualTo(stored(NEW_DAY));
        assertThat(raw.get("moment")).isEqualTo(stored(NEW_MOMENT));

        final Schedule read = service.findById(collection(Schedule.class).withId("s1")).get();
        assertThat(read.getDay()).isEqualTo(NEW_DAY);
        assertThat(read.getMoment()).isEqualTo(NEW_MOMENT);
    }

    @Test
    void setEntityStoresTheSameValuesAsAttributeWrites() {
        createSchedule();

        final Map<String, Object> raw = rawDocument(SCHEDULE);
        assertThat(raw.get("day")).isEqualTo(stored(DAY));
        assertThat(raw.get("moment")).isEqualTo(stored(MOMENT));
    }

    @Test
    void setAttributeWritesTemporals() {
        createSchedule();

        service.set(setNewValues());

        assertNewValuesStoredAndReadBack();
    }

    @Test
    void updateAttributeWritesTemporals() {
        createSchedule();

        service.update(updateNewValues());

        assertNewValuesStoredAndReadBack();
    }

    @Test
    void batchSetAttributeWritesTemporals() {
        createSchedule();

        service.writeInBatch(batch -> batch.set(setNewValues()));

        assertNewValuesStoredAndReadBack();
    }

    @Test
    void batchUpdateAttributeWritesTemporals() {
        createSchedule();

        service.writeInBatch(batch -> batch.update(updateNewValues()));

        assertNewValuesStoredAndReadBack();
    }

    @Test
    void transactionSetAttributeWritesTemporals() {
        createSchedule();

        service.runTransaction(tx -> {
            tx.set(setNewValues());
            return null;
        });

        assertNewValuesStoredAndReadBack();
    }

    @Test
    void transactionUpdateAttributeWritesTemporals() {
        createSchedule();

        service.runTransaction(tx -> {
            tx.update(updateNewValues());
            return null;
        });

        assertNewValuesStoredAndReadBack();
    }

    @Test
    void nullTemporalsAreStoredAsNull() {
        final Schedule schedule = new Schedule();
        schedule.setId("s1");

        service.set(schedule);

        final Map<String, Object> raw = rawDocument(SCHEDULE);
        assertThat(raw).containsEntry("day", null).containsEntry("moment", null);
        final Schedule read = service.findById(collection(Schedule.class).withId("s1")).get();
        assertThat(read.getDay()).isNull();
        assertThat(read.getMoment()).isNull();
    }

    @Test
    void setEntityLeavesOutANullLocalDateTimeCreateTime() {
        final Audit audit = new Audit();
        audit.setId("a1");
        audit.setDisplayName("x");

        service.set(audit);

        final Map<String, Object> raw = rawDocument("audit/a1");
        assertThat(raw).doesNotContainKey("createdAt");
        assertThat(raw.get("updatedAt")).isInstanceOf(Timestamp.class);
    }

    @Test
    void createStampsALocalDateTimeCreateTime() {
        final Audit audit = new Audit();
        audit.setId("a1");
        audit.setDisplayName("x");

        service.create(audit);

        assertThat(rawDocument("audit/a1").get("createdAt")).isInstanceOf(Timestamp.class);
    }

    @Test
    void setEntityKeepsAStoredLocalDateTimeCreateTime() {
        final Audit audit = new Audit();
        audit.setId("a1");
        audit.setDisplayName("x");
        service.create(audit);
        final Object created = rawDocument("audit/a1").get("createdAt");

        final Audit again = new Audit();
        again.setId("a1");
        again.setDisplayName("y");
        service.set(again);

        final Map<String, Object> raw = rawDocument("audit/a1");
        assertThat(raw.get("createdAt")).isEqualTo(created);
        assertThat(raw.get("displayName")).isEqualTo("y");
    }

    @Test
    void setEntityAttributeDoesNotStampTheCreateTimeInMemory() {
        final Audit audit = new Audit();
        audit.setId("a1");
        audit.setDisplayName("x");

        service.set(audit, Audit_.displayName);

        final Map<String, Object> raw = rawDocument("audit/a1");
        assertThat(raw.get("displayName")).isEqualTo("x");
        assertThat(audit.getCreatedAt()).isNull();
    }
}
