package io.github.bgizdov.firestore.mapper.it;

import static io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder.collection;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.cloud.Timestamp;
import com.google.cloud.firestore.SetOptions;
import io.github.bgizdov.firestore.mapper.PersistenceService;
import io.github.bgizdov.firestore.mapper.exception.OptimisticLockException;
import io.github.bgizdov.firestore.mapper.it.entity.Money;
import io.github.bgizdov.firestore.mapper.it.entity.Note;
import io.github.bgizdov.firestore.mapper.it.entity.Note_;
import io.github.bgizdov.firestore.mapper.it.entity.Person;
import io.github.bgizdov.firestore.mapper.it.entity.PersonNote;
import io.github.bgizdov.firestore.mapper.it.entity.PersonNote_;
import io.github.bgizdov.firestore.mapper.it.entity.VersionedNote;
import io.github.bgizdov.firestore.mapper.metadata.AttributeValue;
import io.github.bgizdov.firestore.mapper.metadata.SetAttribute;
import io.github.bgizdov.firestore.mapper.provider.firestore.PersistenceConfig;
import io.github.bgizdov.firestore.mapper.provider.firestore.PersistenceServiceFactory;
import io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder;
import io.github.bgizdov.firestore.mapper.query.Aggregation;
import io.github.bgizdov.firestore.mapper.query.Page;
import io.github.bgizdov.firestore.mapper.util.DateHelper;
import io.github.bgizdov.firestore.mapper.util.PropertyNamingStrategies;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/**
 * Records as entities: {@code create} returns a new record carrying the id, the times and the version; the other
 * writes stamp the times into the written map only; reads fill the id and the version through the constructor.
 */
class RecordEntityIT extends EmulatorTestSupport {

    record NoteSummary(String noteText, Integer stars) {
    }

    private static Date date(final Object stored) {
        return ((Timestamp) stored).toDate();
    }

    private static Instant instant(final Timestamp t) {
        return Instant.ofEpochSecond(t.getSeconds(), t.getNanos());
    }

    private Timestamp storedUpdateTime(final String path) throws Exception {
        return firestore.document(path).get().get().getUpdateTime();
    }

    private Note findNote(final String id) {
        return service.findById(collection(Note.class).withId(id)).orElseThrow();
    }

    private VersionedNote findVersioned(final String id) {
        return service.findById(collection(VersionedNote.class).withId(id)).orElseThrow();
    }

    @Test
    void createWithAGeneratedIdReturnsANewRecordWithTheIdAndBothTimes() {
        final Note note = Note.of(null, "first", 4);

        final Note created = service.create(note);

        assertThat(created).isNotSameAs(note);
        assertThat(note).isEqualTo(Note.of(null, "first", 4));
        assertThat(created.id()).isNotNull();
        assertThat(created.created()).isNotNull();
        assertThat(created.updated()).isEqualTo(DateHelper.toLocalDateTime(created.created()));
        final Map<String, Object> raw = rawDocument("note/" + created.id());
        assertThat(raw).containsEntry("id", created.id()).containsEntry("noteText", "first")
            .containsEntry("stars", 4L).doesNotContainKey("scratch");
        assertThat(date(raw.get("created"))).isEqualTo(created.created());
        assertThat(date(raw.get("updated"))).isEqualTo(created.created());
        assertThat(findNote(created.id())).isEqualTo(created);
    }

    @Test
    void createWithAnIdKeepsItAndEveryComponentAnnotationApplies() {
        final Note note = new Note("n1", "first", 4, null, null, new Money(250, "EUR"), LocalDate.of(2026, 12, 13), "temp");

        final Note created = service.create(note);

        assertThat(created.id()).isEqualTo("n1");
        assertThat(created.scratch()).isEqualTo("temp");
        final Map<String, Object> raw = rawDocument("note/n1");
        assertThat(raw).containsEntry("price", "EUR:250").doesNotContainKey("scratch");
        assertThat(date(raw.get("day"))).isEqualTo(DateHelper.toDate(LocalDate.of(2026, 12, 13)));
        assertThat(findNote("n1")).isEqualTo(new Note("n1", "first", 4, created.created(), created.updated(),
            new Money(250, "EUR"), LocalDate.of(2026, 12, 13), null));
    }

    @Test
    void theIdIsReadFromThePath() throws Exception {
        firestore.document("note/n1").set(Map.of("id", "stale", "noteText", "raw")).get();

        assertThat(findNote("n1").id()).isEqualTo("n1");
        assertThat(service.find(collection(Note.class))).extracting(Note::id).containsExactly("n1");
    }

    @Test
    void findPageCountProjectionAggregationAndDelete() {
        service.create(Note.of("n1", "first", 4));
        service.create(Note.of("n2", "second", 2));
        service.create(Note.of("n3", "third", 5));

        assertThat(service.find(collection(Note.class).whereGreaterThan(Note_.stars, 3).orderBy(Note_.stars)))
            .extracting(Note::id).containsExactly("n1", "n3");
        final Page<Note> page = service.page(collection(Note.class).orderBy(Note_.stars), 2);
        assertThat(page.getItems()).extracting(Note::id).containsExactly("n2", "n1");
        assertThat(service.page(collection(Note.class).orderBy(Note_.stars), 2, page.nextPageToken().orElseThrow())
            .getItems()).extracting(Note::id).containsExactly("n3");
        assertThat(service.count(collection(Note.class))).isEqualTo(3L);
        assertThat(service.find(collection(Note.class).orderBy(Note_.stars).project(NoteSummary.class)))
            .containsExactly(new NoteSummary("second", 2), new NoteSummary("first", 4), new NoteSummary("third", 5));
        final Aggregation<Note, Number> sum = Aggregation.sum(Note_.stars);
        assertThat(service.aggregate(collection(Note.class), sum).get(sum)).isEqualTo(11L);

        service.delete(findNote("n2"));

        assertThat(rawDocument("note/n2")).isNull();
        assertThat(service.count(collection(Note.class))).isEqualTo(2L);
    }

    @Test
    void setStampsTheUpdateTimeIntoTheWriteOnlyAndKeepsTheStoredCreateTime() {
        final Note created = service.create(Note.of("n1", "first", 4));
        final Note changed = Note.of("n1", "changed", 5);

        service.set(changed);

        assertThat(changed).isEqualTo(Note.of("n1", "changed", 5));
        final Map<String, Object> raw = rawDocument("note/n1");
        assertThat(raw).containsEntry("noteText", "changed").containsEntry("stars", 5L);
        assertThat(date(raw.get("created"))).isEqualTo(created.created());
        assertThat(date(raw.get("updated"))).isAfterOrEqualTo(created.created());
        assertThat(raw.get("updated")).isNotNull();
    }

    @Test
    void setOverwriteStampsAMissingCreateTimeIntoTheWriteOnly() {
        final Note note = Note.of("n1", "first", 4);

        service.setOverwrite(note);

        assertThat(note.created()).isNull();
        assertThat(note.updated()).isNull();
        final Map<String, Object> raw = rawDocument("note/n1");
        assertThat(raw.get("created")).isNotNull();
        assertThat(raw.get("updated")).isEqualTo(raw.get("created"));
    }

    @Test
    void setOfOneAttributeWritesThatFieldOnly() {
        service.create(Note.of("n1", "first", 4));
        final Note changed = Note.of("n1", "changed", 5);

        service.set(changed, Note_.stars);

        assertThat(changed).isEqualTo(Note.of("n1", "changed", 5));
        assertThat(rawDocument("note/n1")).containsEntry("stars", 5L).containsEntry("noteText", "first");
    }

    @Test
    void setOfTheUpdateTimeAttributeWritesTheStamp() throws Exception {
        firestore.document("note/n1").set(Map.of("noteText", "raw")).get();

        service.set(Note.of("n1", "ignored", 1), Note_.updated);

        assertThat(rawDocument("note/n1")).containsEntry("noteText", "raw").containsKey("updated");
        assertThat(rawDocument("note/n1").get("updated")).isNotNull();
    }

    @Test
    void attributeWritesFindTheRecordByItsKeys() {
        service.create(Note.of("n1", "first", 4));

        service.set(SetAttribute.<Note, String, String>withKeys(Note_.id, "n1").set(Note_.noteText, "by key"));

        assertThat(findNote("n1").noteText()).isEqualTo("by key");
        assertThat(service.findById(QueryBuilder.withKeys(AttributeValue.with(Note_.id, "n1").build())))
            .contains(findNote("n1"));
    }

    @Test
    void createOfAVersionedRecordReturnsTheVersion() throws Exception {
        final VersionedNote created = service.create(new VersionedNote(null, "v", null, null, null));

        final String path = "versioned_note/" + created.id();
        assertThat(created.version()).isEqualTo(instant(storedUpdateTime(path)));
        assertThat(created.created()).isNotNull().isEqualTo(created.updated());
        assertThat(rawDocument(path)).doesNotContainKey("version");
        assertThat(findVersioned(created.id())).isEqualTo(created);
    }

    @Test
    void aVersionedRecordMustBeReReadBeforeItsNextWrite() throws Exception {
        final VersionedNote created = service.create(new VersionedNote("v1", "first", null, null, null));

        service.set(created.withText("second"));

        assertThatThrownBy(() -> service.set(created.withText("third")))
            .isInstanceOf(OptimisticLockException.class);
        final VersionedNote reread = findVersioned("v1");
        assertThat(reread.noteText()).isEqualTo("second");
        assertThat(reread.version()).isEqualTo(instant(storedUpdateTime("versioned_note/v1")));
        assertThat(reread.created()).isEqualTo(created.created());

        service.set(reread.withText("third"));

        assertThat(findVersioned("v1").noteText()).isEqualTo("third");
    }

    @Test
    void aStoredVersionKeyIsIgnored() throws Exception {
        firestore.document("versioned_note/v1").set(Map.of("noteText", "raw", "version", Timestamp.ofTimeSecondsAndNanos(5, 0))).get();

        final VersionedNote read = findVersioned("v1");

        assertThat(read.version()).isEqualTo(instant(storedUpdateTime("versioned_note/v1")));
    }

    @Test
    void aRecordInASubCollectionLivesUnderItsParent() {
        final PersonNote created = service.create(new PersonNote(null, "p1", "hello"));

        assertThat(rawDocument("person/p1/person_note/" + created.id())).containsEntry("noteText", "hello")
            .containsEntry("personId", "p1");
        assertThat(service.findById(collection(Person.class).withId("p1").subCollection(PersonNote.class).withId(created.id())))
            .contains(created);
        assertThat(service.find(collection(Person.class).withId("p1").subCollection(PersonNote.class)
            .whereEqualTo(PersonNote_.noteText, "hello"))).containsExactly(created);
        assertThat(service.findById(QueryBuilder.withKeys(
            AttributeValue.with(PersonNote_.id, created.id()).with(PersonNote_.personId, "p1").build())))
            .contains(created);
    }

    @Test
    void batchCreateReturnsANewRecordWithTheIdAndTimesButNoVersion() throws Exception {
        final Note[] note = new Note[1];
        final VersionedNote[] versioned = new VersionedNote[1];
        final VersionedNote argument = new VersionedNote(null, "v", null, null, null);

        service.writeInBatch(batch -> {
            note[0] = batch.create(Note.of(null, "batched", 3));
            versioned[0] = batch.create(argument);
        });

        assertThat(note[0].id()).isNotNull();
        assertThat(note[0].created()).isNotNull();
        assertThat(note[0].updated()).isEqualTo(DateHelper.toLocalDateTime(note[0].created()));
        assertThat(findNote(note[0].id())).isEqualTo(note[0]);
        assertThat(argument.id()).isNull();
        assertThat(versioned[0].id()).isNotNull();
        assertThat(versioned[0].version()).isNull();
        assertThat(rawDocument("versioned_note/" + versioned[0].id())).containsEntry("id", versioned[0].id());
    }

    @Test
    void batchSetMergesAndSetOverwriteReplacesWithTheStampsInTheWrite() throws Exception {
        final Note created = service.create(Note.of("n1", "first", 4));
        firestore.document("note/n1").set(Map.of("extra", "kept"), SetOptions.merge()).get();
        final Note changed = Note.of("n1", "changed", 5);

        service.writeInBatch(batch -> batch.set(changed));

        Map<String, Object> raw = rawDocument("note/n1");
        assertThat(raw).containsEntry("noteText", "changed").containsEntry("extra", "kept");
        assertThat(date(raw.get("created"))).isEqualTo(created.created());
        assertThat(raw.get("updated")).isNotNull();
        assertThat(changed).isEqualTo(Note.of("n1", "changed", 5));

        service.writeInBatch(batch -> batch.setOverwrite(Note.of("n1", "replaced", 1)));

        raw = rawDocument("note/n1");
        assertThat(raw).containsEntry("noteText", "replaced").doesNotContainKey("extra");
        assertThat(raw.get("created")).isNotNull().isEqualTo(raw.get("updated"));
    }

    @Test
    void aTransactionReadsTheIdAndTheVersionAndWritesWithIt() throws Exception {
        service.create(new VersionedNote("v1", "first", null, null, null));

        final VersionedNote read = service.runTransaction(tx -> {
            final VersionedNote found = tx.findById(collection(VersionedNote.class).withId("v1")).orElseThrow();
            final VersionedNote listed = tx.get(collection(VersionedNote.class)).get(0);
            assertThat(listed).isEqualTo(found);
            tx.set(found.withText("in transaction"));
            return found;
        });

        assertThat(read.id()).isEqualTo("v1");
        assertThat(read.version()).isNotNull();
        final VersionedNote after = findVersioned("v1");
        assertThat(after.noteText()).isEqualTo("in transaction");
        assertThat(after.version()).isAfter(read.version());
        assertThatThrownBy(() -> service.writeInBatch(batch -> batch.set(read.withText("stale"))))
            .isInstanceOf(OptimisticLockException.class);
    }

    @Test
    void aRecordFollowsTheNamingStrategyAndPrefixOfItsService() throws Exception {
        final PersistenceService snake = PersistenceServiceFactory.create(firestore, PersistenceConfig.builder()
            .namingStrategy(PropertyNamingStrategies.SNAKE_CASE).collectionPrefix("fu_").build());

        final Note created = snake.create(Note.of("n1", "snake", 2));

        assertThat(rawDocument("fu_note/n1")).containsEntry("note_text", "snake").doesNotContainKey("noteText");
        assertThat(rawDocument("note/n1")).isNull();
        assertThat(snake.findById(collection(Note.class).withId("n1"))).contains(created);
        assertThat(snake.find(collection(Note.class).whereEqualTo(Note_.noteText, "snake"))).containsExactly(created);
        assertThat(service.findById(collection(Note.class).withId("n1"))).isEqualTo(Optional.empty());
    }
}
