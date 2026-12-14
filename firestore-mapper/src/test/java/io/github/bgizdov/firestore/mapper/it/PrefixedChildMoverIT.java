package io.github.bgizdov.firestore.mapper.it;

import static io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder.collection;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.cloud.Timestamp;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.WriteBatch;
import io.github.bgizdov.firestore.mapper.PersistenceService;
import io.github.bgizdov.firestore.mapper.entity.EntityDeclarationException;
import io.github.bgizdov.firestore.mapper.it.entity.LiteralParentEmployee;
import io.github.bgizdov.firestore.mapper.it.entity.PrefixedEmployee;
import io.github.bgizdov.firestore.mapper.it.entity.PrefixedLogEntry;
import io.github.bgizdov.firestore.mapper.it.entity.PrefixedPerson;
import io.github.bgizdov.firestore.mapper.it.entity.PrefixedPost;
import io.github.bgizdov.firestore.mapper.it.entity.PrefixedTimesheet;
import io.github.bgizdov.firestore.mapper.migration.MoveReport;
import io.github.bgizdov.firestore.mapper.migration.PrefixedChildMover;
import io.github.bgizdov.firestore.mapper.provider.firestore.PersistenceConfig;
import io.github.bgizdov.firestore.mapper.provider.firestore.PersistenceServiceFactory;
import io.github.bgizdov.firestore.mapper.util.PropertyNamingStrategies;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * The 2.x to 3.0 data mover. The "old" documents are written with the plain SDK at the 2.x layout: every
 * ancestor segment named by a class unprefixed, the document's own collection prefixed.
 */
class PrefixedChildMoverIT extends EmulatorTestSupport {

    private static final PersistenceConfig CONFIG = PersistenceConfig.builder()
        .collectionPrefix("fu_").namingStrategy(PropertyNamingStrategies.SNAKE_CASE).build();

    @Override
    protected PersistenceService createService(final Firestore firestore) {
        return PersistenceServiceFactory.create(firestore, CONFIG);
    }

    private static Map<String, Object> map(final Object... keysAndValues) {
        final Map<String, Object> map = new HashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            map.put((String) keysAndValues[i], keysAndValues[i + 1]);
        }
        return map;
    }

    private void write(final String path, final Map<String, Object> data) {
        try {
            firestore.document(path).set(data).get();
        } catch (final Exception e) {
            throw new IllegalStateException("Failed to write " + path, e);
        }
    }

    private DocumentSnapshot snapshot(final String path) {
        try {
            return firestore.document(path).get().get();
        } catch (final Exception e) {
            throw new IllegalStateException("Failed to read " + path, e);
        }
    }

    private void write2xEmployee(final String personId, final String employeeId) {
        write("person/" + personId + "/fu_employee/" + employeeId,
            map("employee_id", employeeId, "person_id", personId, "salary", 10L));
    }

    private void write2xTimesheet(final String personId, final String employeeId, final String timesheetId) {
        write("person/" + personId + "/employee/" + employeeId + "/fu_timesheet/" + timesheetId,
            map("timesheet_id", timesheetId, "employee_id", employeeId, "person_id", personId, "hours", 8L));
    }

    private PrefixedChildMover.Builder mover() {
        return PrefixedChildMover.builder(firestore, CONFIG);
    }

    @Test
    void movesEveryLevelToUnderThePrefixedParent() {
        write2xEmployee("p1", "e1");
        write2xTimesheet("p1", "e1", "t1");

        final MoveReport report = mover().entityClasses(PrefixedEmployee.class, PrefixedTimesheet.class).run();

        assertThat(report.moved()).isEqualTo(2);
        assertThat(report.skippedExisting()).isEmpty();
        assertThat(rawDocument("fu_person/p1/fu_employee/e1"))
            .isEqualTo(map("employee_id", "e1", "person_id", "p1", "salary", 10L));
        assertThat(rawDocument("fu_person/p1/fu_employee/e1/fu_timesheet/t1"))
            .isEqualTo(map("timesheet_id", "t1", "employee_id", "e1", "person_id", "p1", "hours", 8L));
        assertThat(rawDocument("person/p1/fu_employee/e1")).isNull();
        assertThat(rawDocument("person/p1/employee/e1/fu_timesheet/t1")).isNull();

        final Optional<PrefixedTimesheet> read = service.findById(collection(PrefixedPerson.class).withId("p1")
            .subCollection(PrefixedEmployee.class).withId("e1").subCollection(PrefixedTimesheet.class).withId("t1"));
        assertThat(read).isPresent();
        assertThat(read.get().getHours()).isEqualTo(8);
    }

    @Test
    void dryRunReportsThePlanAndWritesNothing() {
        write2xEmployee("p1", "e1");
        write2xTimesheet("p1", "e1", "t1");

        final MoveReport report = mover().entityClasses(PrefixedEmployee.class, PrefixedTimesheet.class).dryRun(true).run();

        assertThat(report.moved()).isZero();
        assertThat(report.skippedExisting()).isEmpty();
        assertThat(report.planned()).containsExactlyInAnyOrder(
            new MoveReport.Move("person/p1/fu_employee/e1", "fu_person/p1/fu_employee/e1"),
            new MoveReport.Move("person/p1/employee/e1/fu_timesheet/t1",
                "fu_person/p1/fu_employee/e1/fu_timesheet/t1"));
        assertThat(rawDocument("person/p1/fu_employee/e1")).isNotNull();
        assertThat(rawDocument("person/p1/employee/e1/fu_timesheet/t1")).isNotNull();
        assertThat(rawDocument("fu_person/p1/fu_employee/e1")).isNull();
        assertThat(rawDocument("fu_person/p1/fu_employee/e1/fu_timesheet/t1")).isNull();
    }

    @Test
    void aClassGivenTwiceIsPlannedOnce() {
        write2xEmployee("p1", "e1");

        final MoveReport report = mover().entityClasses(PrefixedEmployee.class, PrefixedEmployee.class)
            .entityClasses(PrefixedEmployee.class).dryRun(true).run();

        assertThat(report.planned()).containsExactly(
            new MoveReport.Move("person/p1/fu_employee/e1", "fu_person/p1/fu_employee/e1"));
    }

    @Test
    void runningAgainMovesNothing() {
        write2xEmployee("p1", "e1");
        write2xTimesheet("p1", "e1", "t1");
        mover().entityClasses(PrefixedEmployee.class, PrefixedTimesheet.class).run();

        final MoveReport second = mover().entityClasses(PrefixedEmployee.class, PrefixedTimesheet.class).run();

        assertThat(second.moved()).isZero();
        assertThat(second.skippedExisting()).isEmpty();
        assertThat(second.planned()).isEmpty();
        assertThat(rawDocument("fu_person/p1/fu_employee/e1/fu_timesheet/t1")).isNotNull();
    }

    @Test
    void anExistingTargetWinsAndTheOldDocumentStays() {
        write2xEmployee("p1", "e1");
        write2xEmployee("p1", "e2");
        write("fu_person/p1/fu_employee/e1", map("employee_id", "e1", "person_id", "p1", "salary", 99L));

        final MoveReport report = mover().entityClasses(PrefixedEmployee.class).run();

        assertThat(report.moved()).isEqualTo(1);
        assertThat(report.skippedExisting()).containsExactly(
            new MoveReport.Move("person/p1/fu_employee/e1", "fu_person/p1/fu_employee/e1"));
        assertThat(rawDocument("fu_person/p1/fu_employee/e1")).containsEntry("salary", 99L);
        assertThat(rawDocument("person/p1/fu_employee/e1")).isNotNull();
        assertThat(rawDocument("person/p1/fu_employee/e2")).isNull();
        assertThat(rawDocument("fu_person/p1/fu_employee/e2")).isNotNull();
    }

    @Test
    void dryRunAlsoReportsExistingTargets() {
        write2xEmployee("p1", "e1");
        write("fu_person/p1/fu_employee/e1", map("employee_id", "e1"));

        final MoveReport report = mover().entityClasses(PrefixedEmployee.class).dryRun(true).run();

        assertThat(report.planned()).isEmpty();
        assertThat(report.skippedExisting()).hasSize(1);
    }

    @Test
    void aMissingCreateTimeIsFilledFromTheDocumentCreateTime() {
        write("person/p1/fu_post/a", map("post_id", "a", "person_id", "p1", "title", "no time"));
        final Timestamp stored = Timestamp.ofTimeSecondsAndNanos(1_000_000_000L, 0);
        write("person/p1/fu_post/b", map("post_id", "b", "person_id", "p1", "title", "has time", "posted_at", stored));
        write("person/p1/fu_post/c", map("post_id", "c", "person_id", "p1", "title", "null time", "posted_at", null));
        final Timestamp createdA = snapshot("person/p1/fu_post/a").getCreateTime();
        final Timestamp createdC = snapshot("person/p1/fu_post/c").getCreateTime();

        mover().entityClasses(PrefixedPost.class).run();

        // a Date has millisecond precision, so that is what a 3.0 create would have stored
        assertThat(rawDocument("fu_person/p1/fu_post/a").get("posted_at")).isEqualTo(Timestamp.of(createdA.toDate()));
        assertThat(rawDocument("fu_person/p1/fu_post/b").get("posted_at")).isEqualTo(stored);
        assertThat(rawDocument("fu_person/p1/fu_post/c").get("posted_at")).isEqualTo(Timestamp.of(createdC.toDate()));
        final Optional<PrefixedPost> read = service.findById(collection(PrefixedPerson.class).withId("p1")
            .subCollection(PrefixedPost.class).withId("a"));
        assertThat(read).isPresent();
        assertThat(read.get().getPostedAt()).isEqualTo(createdA.toDate());
    }

    @Test
    void aLocalDateTimeCreateTimeIsFilledToo() {
        write("person/p1/fu_log_entry/l1", map("entry_id", "l1", "person_id", "p1"));
        final Timestamp created = snapshot("person/p1/fu_log_entry/l1").getCreateTime();

        mover().entityClasses(PrefixedLogEntry.class).run();

        assertThat(rawDocument("fu_person/p1/fu_log_entry/l1").get("logged_at")).isEqualTo(Timestamp.of(created.toDate()));
        final Optional<PrefixedLogEntry> read = service.findById(collection(PrefixedPerson.class).withId("p1")
            .subCollection(PrefixedLogEntry.class).withId("l1"));
        assertThat(read).isPresent();
        assertThat(read.get().getLoggedAt())
            .isEqualTo(LocalDateTime.ofInstant(created.toDate().toInstant(), ZoneOffset.UTC));
    }

    @Test
    void aClassWithoutCreateTimeGetsNoExtraField() {
        write2xEmployee("p1", "e1");

        mover().entityClasses(PrefixedEmployee.class).run();

        assertThat(rawDocument("fu_person/p1/fu_employee/e1")).containsOnlyKeys("employee_id", "person_id", "salary");
    }

    @Test
    void literalParentsAndDocumentsOutsideTheOldLayoutAreLeftAlone() {
        // a literal parent is the same in both layouts: there is nothing to move
        write("fu_person/p1/fu_staff/s1", map("staff_id", "s1", "person_id", "p1"));
        // an unrelated collection that happens to share the collection id
        write("other/x/fu_employee/e9", map("employee_id", "e9"));
        // already the 3.0 layout
        write("fu_person/p1/fu_employee/e3", map("employee_id", "e3"));

        final MoveReport report = mover().entityClasses(LiteralParentEmployee.class, PrefixedEmployee.class).run();

        assertThat(report.moved()).isZero();
        assertThat(report.skippedExisting()).isEmpty();
        assertThat(rawDocument("fu_person/p1/fu_staff/s1")).isNotNull();
        assertThat(rawDocument("other/x/fu_employee/e9")).isNotNull();
        assertThat(rawDocument("fu_person/p1/fu_employee/e3")).isNotNull();
    }

    @Test
    void withoutAPrefixThereIsNothingToMove() {
        write("person/p1/employee/e1", map("employee_id", "e1"));

        final MoveReport report = PrefixedChildMover.builder(firestore, PersistenceConfig.builder().build())
            .entityClasses(PrefixedEmployee.class).run();

        assertThat(report.moved()).isZero();
        assertThat(rawDocument("person/p1/employee/e1")).isNotNull();
    }

    @Test
    void moreDocumentsThanOneBatchAreMovedInPages() throws Exception {
        final int count = 520;
        for (int from = 0; from < count; from += 200) {
            final WriteBatch batch = firestore.batch();
            for (int i = from; i < Math.min(count, from + 200); i++) {
                batch.set(firestore.document("person/p1/fu_employee/e" + i), map("employee_id", "e" + i, "person_id", "p1"));
            }
            batch.commit().get();
        }

        final MoveReport report = mover().entityClasses(PrefixedEmployee.class).run();

        assertThat(report.moved()).isEqualTo(count);
        assertThat(firestore.collection("fu_person/p1/fu_employee").get().get().size()).isEqualTo(count);
        assertThat(firestore.collection("person/p1/fu_employee").get().get().size()).isZero();
    }

    @Test
    void rejectsWhatItCannotMove() {
        assertThatThrownBy(() -> mover().run()).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> mover().entityClasses(String.class).run()).isInstanceOf(EntityDeclarationException.class);
        assertThatThrownBy(() -> PrefixedChildMover.builder(null, CONFIG)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> PrefixedChildMover.builder(firestore, null)).isInstanceOf(NullPointerException.class);
    }
}
