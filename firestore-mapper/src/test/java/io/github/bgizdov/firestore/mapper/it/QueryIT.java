package io.github.bgizdov.firestore.mapper.it;

import static io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder.collection;
import static io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder.collectionGroup;
import static org.assertj.core.api.Assertions.assertThat;

import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Filter;
import io.github.bgizdov.firestore.mapper.it.entity.Employee;
import io.github.bgizdov.firestore.mapper.it.entity.Employee_;
import io.github.bgizdov.firestore.mapper.it.entity.Person;
import io.github.bgizdov.firestore.mapper.it.entity.Person_;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Characterises reads, queries and aggregates.
 * Seed: persons p1 (Ada, 36, [a,b]), p2 (Bob, 25, [b]), p3 (Cy, 52, []);
 * employees e1 (p1, 5000), e2 (p1, 900), e3 (p2, 3000).
 *
 * <p>Emulator gaps (disabled tests): none.
 */
class QueryIT extends EmulatorTestSupport {

    @BeforeEach
    void seed() {
        service.create(person("p1", "Ada", 36, Arrays.asList("a", "b")));
        service.create(person("p2", "Bob", 25, Arrays.asList("b")));
        service.create(person("p3", "Cy", 52, Collections.<String>emptyList()));
        service.create(employee("e1", "p1", 5000));
        service.create(employee("e2", "p1", 900));
        service.create(employee("e3", "p2", 3000));
    }

    private Person person(final String id, final String name, final Integer age, final List<String> tags) {
        final Person p = new Person();
        p.setPersonId(id);
        p.setName(name);
        p.setAge(age);
        p.setTags(tags);
        return p;
    }

    private Employee employee(final String id, final String personId, final Integer salary) {
        final Employee e = new Employee();
        e.setEmployeeId(id);
        e.setPersonId(personId);
        e.setSalary(salary);
        return e;
    }

    private List<String> personIds(final List<Person> persons) {
        final List<String> ids = new ArrayList<String>();
        for (final Person p : persons) {
            ids.add(p.getPersonId());
        }
        return ids;
    }

    private List<String> employeeIds(final List<Employee> employees) {
        final List<String> ids = new ArrayList<String>();
        for (final Employee e : employees) {
            ids.add(e.getEmployeeId());
        }
        return ids;
    }

    @Test
    void findByIdPresentAndAbsent() {
        final Optional<Person> present = service.findById(collection(Person.class).withId("p1"));
        final Optional<Person> absent = service.findById(collection(Person.class).withId("nope"));

        assertThat(present).isPresent();
        assertThat(present.get().getName()).isEqualTo("Ada");
        assertThat(absent).isEqualTo(Optional.empty());
    }

    @Test
    void findSnapshotById() {
        final Optional<DocumentSnapshot> snapshot =
            service.findSnapshotById(collection(Person.class).withId("p1"));

        assertThat(snapshot).isPresent();
        assertThat(snapshot.get().getId()).isEqualTo("p1");
    }

    @Test
    void whereEqualAndNotEqual() {
        assertThat(personIds(service.find(collection(Person.class).whereEqualTo(Person_.name, "Ada"))))
            .containsExactlyInAnyOrder("p1");
        assertThat(personIds(service.find(collection(Person.class).whereNotEqualTo(Person_.name, "Ada"))))
            .containsExactlyInAnyOrder("p2", "p3");
    }

    @Test
    void whereComparisons() {
        assertThat(personIds(service.find(collection(Person.class).whereGreaterThan(Person_.age, 36))))
            .containsExactlyInAnyOrder("p3");
        assertThat(personIds(service.find(collection(Person.class).whereGreaterThanOrEqualTo(Person_.age, 36))))
            .containsExactlyInAnyOrder("p1", "p3");
        assertThat(personIds(service.find(collection(Person.class).whereLessThan(Person_.age, 36))))
            .containsExactlyInAnyOrder("p2");
        assertThat(personIds(service.find(collection(Person.class).whereLessThanOrEqualTo(Person_.age, 36))))
            .containsExactlyInAnyOrder("p1", "p2");
    }

    @Test
    void whereInAndNotIn() {
        final List<String> names = Arrays.asList("Ada", "Bob");

        assertThat(personIds(service.find(collection(Person.class).whereIn(Person_.name, names))))
            .containsExactlyInAnyOrder("p1", "p2");
        assertThat(personIds(service.find(collection(Person.class).whereNotIn(Person_.name, names))))
            .containsExactlyInAnyOrder("p3");
    }

    @Test
    void whereArrayContainsAndAny() {
        assertThat(personIds(service.find(collection(Person.class).whereArrayContains(Person_.tags, "a"))))
            .containsExactlyInAnyOrder("p1");
        assertThat(personIds(service.find(
            collection(Person.class).whereArrayContainsAny(Person_.tags, Arrays.<Object>asList("a", "b")))))
            .containsExactlyInAnyOrder("p1", "p2");
    }

    @Test
    void whereByStringField() {
        assertThat(personIds(service.find(collection(Person.class).whereEqualTo("name", "Ada"))))
            .containsExactlyInAnyOrder("p1");
    }

    @Test
    void whereWithFilter() {
        final Filter filter = Filter.or(Filter.equalTo("name", "Ada"), Filter.equalTo("name", "Bob"));

        assertThat(personIds(service.find(collection(Person.class).where(filter))))
            .containsExactlyInAnyOrder("p1", "p2");
    }

    @Test
    void orderLimitOffset() {
        assertThat(personIds(service.find(collection(Person.class).orderBy(Person_.age))))
            .containsExactly("p2", "p1", "p3");
        assertThat(personIds(service.find(collection(Person.class).orderByDesc(Person_.age))))
            .containsExactly("p3", "p1", "p2");
        assertThat(personIds(service.find(collection(Person.class).orderBy(Person_.age).limit(2))))
            .containsExactly("p2", "p1");
        assertThat(personIds(service.find(collection(Person.class).orderBy(Person_.age).offset(1))))
            .containsExactly("p1", "p3");
    }

    @Test
    void cursors() {
        assertThat(personIds(service.find(collection(Person.class).orderBy(Person_.age).startAt(36))))
            .containsExactly("p1", "p3");
        assertThat(personIds(service.find(collection(Person.class).orderBy(Person_.age).startAfter(36))))
            .containsExactly("p3");
        assertThat(personIds(service.find(collection(Person.class).orderBy(Person_.age).endAt(36))))
            .containsExactly("p2", "p1");
        assertThat(personIds(service.find(collection(Person.class).orderBy(Person_.age).endBefore(36))))
            .containsExactly("p2");

        final DocumentSnapshot p2 = service.findSnapshotById(collection(Person.class).withId("p2")).get();
        assertThat(personIds(service.find(collection(Person.class).orderBy(Person_.age).startAfter(p2))))
            .containsExactly("p1", "p3");
    }

    @Test
    void selectReturnsOnlyChosenFields() {
        final List<Person> result = service.find(collection(Person.class).select(Person_.name).orderBy(Person_.name));

        assertThat(result).hasSize(3);
        final Person first = result.get(0);
        assertThat(first.getName()).isEqualTo("Ada");
        assertThat(first.getAge()).isNull();
        assertThat(first.getTags()).isNull();
        // the id is not a selected field; record whether the mapper still fills it
        assertThat(first.getPersonId()).isEqualTo("p1");
    }

    @Test
    void subCollectionQuery() {
        final List<Employee> result = service.find(collection(Person.class).withId("p1")
            .subCollection(Employee.class).whereGreaterThan(Employee_.salary, 1000));

        assertThat(employeeIds(result)).containsExactlyInAnyOrder("e1");
    }

    @Test
    void subCollectionFindById() {
        final Optional<Employee> result = service.findById(collection(Person.class).withId("p1")
            .subCollection(Employee.class).withId("e2"));

        assertThat(result).isPresent();
        assertThat(result.get().getEmployeeId()).isEqualTo("e2");
        assertThat(result.get().getPersonId()).isEqualTo("p1");
    }

    @Test
    void collectionGroupQuery() {
        final List<Employee> result =
            service.find(collectionGroup(Employee.class).whereGreaterThan(Employee_.salary, 1000));

        assertThat(employeeIds(result)).containsExactlyInAnyOrder("e1", "e3");
    }

    @Test
    void countMatchesFind() {
        final long count = service.count(collection(Person.class).whereGreaterThan(Person_.age, 30));

        assertThat(count).isEqualTo(2L);
    }

    @Test
    @SuppressWarnings("deprecation")
    void sumOfField() {
        final Object sum = service.sum(collection(Person.class), "age");

        assertThat(sum).isInstanceOf(Long.class);
        assertThat(sum).isEqualTo(113L);
    }
}
