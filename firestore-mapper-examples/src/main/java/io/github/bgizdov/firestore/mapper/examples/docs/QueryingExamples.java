package io.github.bgizdov.firestore.mapper.examples.docs;

import static io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder.collection;
import static io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder.collectionGroup;

import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Filter;
import io.github.bgizdov.firestore.mapper.PersistenceService;
import io.github.bgizdov.firestore.mapper.examples.entity.Employee;
import io.github.bgizdov.firestore.mapper.examples.entity.Employee_;
import io.github.bgizdov.firestore.mapper.examples.entity.Person;
import io.github.bgizdov.firestore.mapper.examples.entity.PersonSummary;
import io.github.bgizdov.firestore.mapper.examples.entity.Person_;
import io.github.bgizdov.firestore.mapper.metadata.AttributeValue;
import io.github.bgizdov.firestore.mapper.query.Aggregation;
import io.github.bgizdov.firestore.mapper.query.AggregationResult;
import io.github.bgizdov.firestore.mapper.query.Page;
import io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

public class QueryingExamples {

    public List<Person> findAll(final PersistenceService service) {
        // tag::find-all[]
        final List<Person> everyone = service.find(collection(Person.class));
        // end::find-all[]
        return everyone;
    }

    public Optional<Person> findById(final PersistenceService service) {
        // tag::find-by-id[]
        final Optional<Person> person = service.findById(collection(Person.class).withId("p1"));
        // end::find-by-id[]
        return person;
    }

    public Optional<DocumentSnapshot> findSnapshot(final PersistenceService service) {
        // tag::find-snapshot[]
        final Optional<DocumentSnapshot> snapshot =
            service.findSnapshotById(collection(Person.class).withId("p1"));
        // end::find-snapshot[]
        return snapshot;
    }

    public List<Person> whereByAttribute(final PersistenceService service) {
        // tag::where-attribute[]
        final List<Person> adults = service.find(
            collection(Person.class)
                .whereGreaterThanOrEqualTo(Person_.age, 18)
                .whereLessThan(Person_.age, 65));
        // end::where-attribute[]
        return adults;
    }

    public List<Person> whereByName(final PersistenceService service) {
        // tag::where-string[]
        final List<Person> found = service.find(collection(Person.class).whereEqualTo("name", "Ada"));
        // end::where-string[]
        return found;
    }

    public List<Person> whereIn(final PersistenceService service) {
        // tag::where-in[]
        final List<Person> found = service.find(
            collection(Person.class).whereIn(Person_.name, Arrays.asList("Ada", "Bob")));
        // end::where-in[]
        return found;
    }

    public List<Employee> whereMapEntry(final PersistenceService service) {
        // tag::where-map[]
        final List<Employee> found = service.find(
            collectionGroup(Employee.class).whereEqualTo(Employee_.phoneNumbers, "home", "555-0100"));
        // end::where-map[]
        return found;
    }

    public List<Person> whereFilter(final PersistenceService service) {
        // tag::where-filter[]
        final Filter filter = Filter.or(
            Filter.equalTo("name", "Ada"),
            Filter.and(Filter.equalTo("name", "Bob"), Filter.greaterThan("age", 20)));
        final List<Person> found = service.find(collection(Person.class).where(filter));
        // end::where-filter[]
        return found;
    }

    public List<Person> ordering(final PersistenceService service) {
        // tag::order-by[]
        final List<Person> oldestFirst = service.find(collection(Person.class).orderByDesc(Person_.age));
        // end::order-by[]
        return oldestFirst;
    }

    public List<Person> limitAndOffset(final PersistenceService service) {
        // tag::limit-offset[]
        final List<Person> page = service.find(
            collection(Person.class).orderBy(Person_.age).offset(20).limit(10));
        // end::limit-offset[]
        return page;
    }

    public List<Person> cursorByValue(final PersistenceService service) {
        // tag::cursor-value[]
        final List<Person> older = service.find(
            collection(Person.class).orderBy(Person_.age).startAfter(36));
        // end::cursor-value[]
        return older;
    }

    public List<Person> cursorBySnapshot(final PersistenceService service, final String lastSeenId) {
        // tag::cursor-snapshot[]
        final DocumentSnapshot last = service
            .findSnapshotById(collection(Person.class).withId(lastSeenId))
            .orElseThrow(() -> new IllegalStateException("No such person: " + lastSeenId));
        final List<Person> nextPage = service.find(
            collection(Person.class).orderBy(Person_.age).startAfter(last).limit(10));
        // end::cursor-snapshot[]
        return nextPage;
    }

    public List<Person> selectFields(final PersistenceService service) {
        // tag::select[]
        final List<Person> names = service.find(
            collection(Person.class).select(Person_.name).orderBy(Person_.name));
        // end::select[]
        return names;
    }

    public long count(final PersistenceService service) {
        // tag::count[]
        final long adults = service.count(collection(Person.class).whereGreaterThan(Person_.age, 30));
        // end::count[]
        return adults;
    }

    @SuppressWarnings("deprecation")
    public Object sum(final PersistenceService service) {
        // tag::sum[]
        final Object totalAge = service.sum(collection(Person.class), "age");
        // end::sum[]
        return totalAge;
    }

    public Optional<Employee> byKeys(final PersistenceService service) {
        // tag::with-keys[]
        final QueryBuilder<Employee> query = QueryBuilder.withKeys(
            AttributeValue.with(Employee_.employeeId, "e1")
                .with(Employee_.personId, "p1")
                .build());
        final Optional<Employee> employee = service.findById(query);
        // end::with-keys[]
        return employee;
    }

    public List<Employee> collectionGroupQuery(final PersistenceService service) {
        // tag::collection-group[]
        final List<Employee> wellPaid = service.find(
            collectionGroup(Employee.class).whereGreaterThan(Employee_.salary, 1000));
        // end::collection-group[]
        return wellPaid;
    }

    public Optional<Double> typedAggregations(final PersistenceService service) {
        // tag::typed-aggregations[]
        final Number total = service.sum(collection(Person.class), Person_.age);
        final Optional<Double> mean = service.average(collection(Person.class), Person_.age);
        // end::typed-aggregations[]
        return mean;
    }

    public long aggregate(final PersistenceService service) {
        // tag::aggregate[]
        final Aggregation<Person, Long> count = Aggregation.count();
        final Aggregation<Person, Number> sum = Aggregation.sum(Person_.age);
        final Aggregation<Person, Optional<Double>> avg = Aggregation.average(Person_.age);
        final AggregationResult result = service.aggregate(collection(Person.class), count, sum, avg);
        final long n = result.get(count);
        // end::aggregate[]
        return n;
    }

    public List<PersonSummary> project(final PersistenceService service) {
        // tag::project[]
        final List<PersonSummary> found = service.find(
            collection(Person.class).orderBy(Person_.age).project(PersonSummary.class));
        // end::project[]
        return found;
    }

    public Page<Person> pages(final PersistenceService service, final String token) {
        // tag::pages[]
        final Page<Person> page = service.page(collection(Person.class).orderBy(Person_.age), 20);
        // later, for example in the next HTTP request
        final Page<Person> next = service.page(collection(Person.class).orderBy(Person_.age), 20, token);
        // end::pages[]
        return next;
    }
}
