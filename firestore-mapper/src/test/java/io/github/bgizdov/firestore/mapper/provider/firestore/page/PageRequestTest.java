package io.github.bgizdov.firestore.mapper.provider.firestore.page;

import static com.google.cloud.firestore.Query.Direction.ASCENDING;
import static com.google.cloud.firestore.Query.Direction.DESCENDING;
import static io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder.collection;
import static io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder.collectionGroup;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.cloud.NoCredentials;
import com.google.cloud.firestore.DocumentReference;
import com.google.cloud.firestore.FieldPath;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.FirestoreOptions;
import io.github.bgizdov.firestore.mapper.exception.PersistenceException;
import io.github.bgizdov.firestore.mapper.it.entity.Employee;
import io.github.bgizdov.firestore.mapper.it.entity.Person;
import io.github.bgizdov.firestore.mapper.it.entity.PersonSummary;
import io.github.bgizdov.firestore.mapper.it.entity.Person_;
import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.MetadataProcessor;
import io.github.bgizdov.firestore.mapper.provider.firestore.EntityHelper;
import io.github.bgizdov.firestore.mapper.provider.firestore.query.Ordering;
import io.github.bgizdov.firestore.mapper.provider.firestore.query.ProjectionImpl;
import io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder;
import io.github.bgizdov.firestore.mapper.util.PropertyNamingStrategies;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PageRequestTest {

    private Firestore firestore;

    @BeforeAll
    static void initMetadata() {
        MetadataProcessor.init("io.github.bgizdov.firestore.mapper.it.entity");
    }

    @BeforeEach
    void setUp() {
        firestore = FirestoreOptions.newBuilder()
            .setProjectId("unit").setHost("localhost:1")
            .setCredentials(NoCredentials.getInstance()).build().getService();
    }

    @AfterEach
    void tearDown() throws Exception {
        EntityHelper.INSTANCE.setPropertyNamingStrategy(null);
        firestore.close();
    }

    private PageRequest<Object> request(final QueryBuilder<?> query, final int size) {
        return new PageRequest<>(firestore, query, query.getSelectedFields(), snapshot -> snapshot, size);
    }

    @Test
    void requiresOrderBy() {
        assertThatThrownBy(() -> request(collection(Person.class), 3))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("A paged query needs at least one explicit orderBy");
        // an inequality filter's implied ordering does not count
        final QueryBuilder<Person> filtered = collection(Person.class);
        filtered.whereGreaterThan(Person_.age, 1);
        assertThatThrownBy(() -> request(filtered, 3))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("A paged query needs at least one explicit orderBy");
    }

    @Test
    void rejectsLimitOffsetAndCursors() {
        final List<Function<QueryBuilder<Person>, Object>> setters = List.of(
            q -> q.limit(5), q -> q.offset(1), q -> q.startAt(30), q -> q.startAfter(30),
            q -> q.endAt(30), q -> q.endBefore(30));
        for (final Function<QueryBuilder<Person>, Object> setter : setters) {
            final QueryBuilder<Person> query = collection(Person.class);
            query.orderBy(Person_.age);
            setter.apply(query);
            assertThatThrownBy(() -> request(query, 3))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("A paged query must not set limit, offset, startAt, startAfter, endAt or endBefore");
        }
    }

    @Test
    void rejectsSizeBelowOne() {
        for (final int size : new int[] {0, -1}) {
            final QueryBuilder<Person> query = collection(Person.class);
            query.orderBy(Person_.age);
            assertThatThrownBy(() -> request(query, size))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Page size must be at least 1, got " + size);
        }
    }

    @Test
    void mapCursorValueRejected() {
        final DocumentReference doc = firestore.document("person/p1");
        final List<Ordering> orderings = List.of(new Ordering("age", ASCENDING), new Ordering("address", ASCENDING));
        final Map<String, Object> stored = Map.of("age", 3L, "address", Map.of("city", "Sofia"));

        assertThatThrownBy(() -> PageRequest.cursorValues(orderings, stored::get, doc))
            .isInstanceOf(PersistenceException.class)
            .hasMessageContaining("'address'")
            .hasMessageContaining("Map");
        assertThatThrownBy(() -> PageRequest.cursorValues(List.of(new Ordering("tags", ASCENDING)),
                field -> List.of("a"), doc))
            .isInstanceOf(PersistenceException.class)
            .hasMessageContaining("'tags'")
            .hasMessageContaining("List");
    }

    @Test
    void cursorValuesInOrderingOrder() {
        final List<Ordering> orderings = List.of(new Ordering("name", DESCENDING), new Ordering("age", ASCENDING));
        assertThat(PageRequest.cursorValues(orderings, Map.<String, Object>of("age", 3L, "name", "Ann")::get,
                firestore.document("person/p1")))
            .containsExactly("Ann", 3L);
    }

    @Test
    void documentIdCursorValueIsTheReference() {
        final DocumentReference doc = firestore.document("person/p1");
        final List<Ordering> orderings = List.of(new Ordering("age", ASCENDING), new Ordering("__name__", DESCENDING));
        assertThat(PageRequest.cursorValues(orderings, Map.<String, Object>of("age", 3L)::get, doc))
            .containsExactly(3L, doc);
    }

    @Test
    void builderChangedAfterPageDoesNotChangePages() {
        final QueryBuilder<Person> query = collection(Person.class);
        query.orderBy(Person_.age);
        final PageRequest<Object> request = request(query, 3);
        query.whereEqualTo("name", "Ann").orderBy(Person_.name).select("name");

        assertThat(request.toFirestoreQuery(null)).isEqualTo(
            firestore.collection("person").orderBy("age").orderBy(FieldPath.documentId(), ASCENDING).limit(4));
    }

    @Test
    void documentIdOrderingGetsNoExtraTieBreak() {
        for (final com.google.cloud.firestore.Query.Direction direction : List.of(ASCENDING, DESCENDING)) {
            final QueryBuilder<Person> query = collection(Person.class);
            if (direction == ASCENDING) {
                query.select(Person_.name).orderBy("__name__");
            } else {
                query.select(Person_.name).orderByDesc("__name__");
            }
            final DocumentReference doc = firestore.document("person/p3");
            final PageToken cursor = new PageToken(List.of(new Ordering("__name__", direction)), List.of(doc), doc);
            final PageRequest<Object> request = request(query, 2);

            assertThat(request.toFirestoreQuery(null)).isEqualTo(
                firestore.collection("person").select("name").orderBy(FieldPath.documentId(), direction).limit(3));
            assertThat(request.toFirestoreQuery(cursor)).isEqualTo(
                firestore.collection("person").select("name").orderBy(FieldPath.documentId(), direction)
                    .startAfter(doc).limit(3));
        }
    }

    @Test
    void documentIdBeforeOtherOrderingsGetsNoExtraTieBreak() {
        final QueryBuilder<Person> query = collection(Person.class);
        query.orderBy("__name__").orderByDesc(Person_.age);
        final DocumentReference doc = firestore.document("person/p3");
        final PageToken cursor = new PageToken(
            List.of(new Ordering("__name__", ASCENDING), new Ordering("age", DESCENDING)), List.of(doc, 30L), doc);

        assertThat(request(query, 2).toFirestoreQuery(cursor)).isEqualTo(
            firestore.collection("person").orderBy(FieldPath.documentId()).orderBy("age", DESCENDING)
                .startAfter(doc, 30L).limit(3));
    }

    @Test
    void queryBuildFailureIsPersistenceException() {
        final QueryBuilder<Person> query = collection(Person.class);
        query.orderBy((Attribute<Person, Integer>) null);

        assertThatThrownBy(() -> request(query, 3)).isInstanceOf(PersistenceException.class);
    }

    @Test
    void blankTokenRejected() {
        final QueryBuilder<Person> query = collection(Person.class);
        query.orderBy(Person_.age);
        final PageRequest<Object> request = request(query, 3);
        for (final String token : new String[] {null, "", "  "}) {
            assertThatThrownBy(() -> request.resume(token))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Page token must not be null or blank");
        }
    }

    @Test
    void firstPageQueryAddsDocumentIdTieBreakAndFetchesOneExtra() {
        final QueryBuilder<Person> query = collection(Person.class);
        query.whereEqualTo("name", "Ann").orderBy(Person_.age);

        assertThat(request(query, 3).toFirestoreQuery(null)).isEqualTo(
            firestore.collection("person").whereEqualTo("name", "Ann").orderBy("age")
                .orderBy(FieldPath.documentId(), ASCENDING).limit(4));
    }

    @Test
    void tieBreakFollowsLastOrderingDirection() {
        final QueryBuilder<Person> query = collection(Person.class);
        query.orderBy(Person_.name).orderByDesc(Person_.age);
        final PageToken cursor = new PageToken(
            List.of(new Ordering("name", ASCENDING), new Ordering("age", DESCENDING)),
            List.of("Ann", 30L), firestore.document("person/p3"));

        assertThat(request(query, 2).toFirestoreQuery(cursor)).isEqualTo(
            firestore.collection("person").orderBy("name").orderBy("age", DESCENDING)
                .orderBy(FieldPath.documentId(), DESCENDING)
                .startAfter("Ann", 30L, firestore.document("person/p3")).limit(3));
    }

    @Test
    void selectGainsOrderingFields() {
        EntityHelper.INSTANCE.setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);
        final QueryBuilder<Person> query = collection(Person.class);
        query.select(Person_.name).orderBy(Person_.lastModified);

        assertThat(request(query, 2).toFirestoreQuery(null)).isEqualTo(
            firestore.collection("person").select("name", "last_modified").orderBy("last_modified")
                .orderBy(FieldPath.documentId(), ASCENDING).limit(3));
    }

    @Test
    void projectionGainsOrderingFields() {
        final QueryBuilder<Person> query = collection(Person.class);
        query.orderByDesc("created");
        final ProjectionImpl<Person, PersonSummary> projection =
            (ProjectionImpl<Person, PersonSummary>) query.project(PersonSummary.class);

        final PageRequest<Object> request = new PageRequest<>(firestore, projection.getQuery(),
            projection.getSelectedFields(), snapshot -> snapshot, 5);

        assertThat(request.toFirestoreQuery(null)).isEqualTo(
            firestore.collection("person").select("name", "age", "created").orderBy("created", DESCENDING)
                .orderBy(FieldPath.documentId(), DESCENDING).limit(6));
    }

    @Test
    void collectionGroupCursorUsesFullDocumentPath() {
        final QueryBuilder<Employee> query = collectionGroup(Employee.class);
        query.orderBy("salary");
        final PageToken cursor = new PageToken(List.of(new Ordering("salary", ASCENDING)), List.of(900L),
            firestore.document("person/p1/employee/e2"));

        assertThat(request(query, 1).toFirestoreQuery(cursor)).isEqualTo(
            firestore.collectionGroup("employee").orderBy("salary").orderBy(FieldPath.documentId(), ASCENDING)
                .startAfter(900L, firestore.document("person/p1/employee/e2")).limit(2));
    }

    @Test
    void queryRecordsOrderingsAndSelection() {
        EntityHelper.INSTANCE.setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);
        final QueryBuilder<Person> query = collection(Person.class);
        assertThat(query.getSelectedFields()).isNull();
        assertThat(query.hasLimitOffsetOrCursor()).isFalse();
        query.orderBy(Person_.lastModified).orderByDesc("address.city").select("a", "b");

        assertThat(query.getOrderings()).containsExactly(
            new Ordering("last_modified", ASCENDING), new Ordering("address.city", DESCENDING));
        assertThat(query.getSelectedFields()).containsExactly("a", "b");
        assertThat(query.hasLimitOffsetOrCursor()).isFalse();
    }
}
