package io.github.bgizdov.firestore.mapper.it;

import static io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder.collection;
import static io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder.collectionGroup;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.bgizdov.firestore.mapper.PersistenceService;
import io.github.bgizdov.firestore.mapper.exception.PersistenceException;
import io.github.bgizdov.firestore.mapper.it.entity.Employee;
import io.github.bgizdov.firestore.mapper.it.entity.Employee_;
import io.github.bgizdov.firestore.mapper.it.entity.Person;
import io.github.bgizdov.firestore.mapper.it.entity.PersonSummary;
import io.github.bgizdov.firestore.mapper.it.entity.Person_;
import io.github.bgizdov.firestore.mapper.query.Page;
import io.github.bgizdov.firestore.mapper.query.Query;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Seed: persons p1..p7 with ages 20, 30, 30, 30, 40, 50, 60 (three equal values of 30), created out of id order.
 */
class PageIT extends EmulatorTestSupport {

    @BeforeEach
    void seed() {
        person("p4", 30);
        person("p7", 60);
        person("p2", 30);
        person("p1", 20);
        person("p6", 50);
        person("p3", 30);
        person("p5", 40);
    }

    private void person(final String id, final int age) {
        final Person p = new Person();
        p.setPersonId(id);
        p.setName("name-" + id);
        p.setAge(age);
        p.setTags(List.of("t"));
        service.create(p);
    }

    private void employee(final String id, final String personId, final int salary) {
        final Employee e = new Employee();
        e.setEmployeeId(id);
        e.setPersonId(personId);
        e.setSalary(salary);
        service.create(e);
    }

    private static List<String> ids(final Page<Person> page) {
        return page.getItems().stream().map(Person::getPersonId).collect(Collectors.toList());
    }

    private static Query<Person> byAge() {
        return collection(Person.class).orderBy(Person_.age);
    }

    @Test
    void walksAllPagesAscendingWithoutSkipsOrRepeats() {
        final Page<Person> first = service.page(byAge(), 3);
        assertThat(ids(first)).containsExactly("p1", "p2", "p3");
        assertThat(first.hasNext()).isTrue();
        assertThat(first.nextPageToken()).isPresent();

        // the boundary falls between p3 and p4, both 30
        final Page<Person> second = first.next();
        assertThat(ids(second)).containsExactly("p4", "p5", "p6");
        assertThat(second.hasNext()).isTrue();

        final Page<Person> third = second.next();
        assertThat(ids(third)).containsExactly("p7");
        assertThat(third.hasNext()).isFalse();

        final List<String> all = new ArrayList<>();
        all.addAll(ids(first));
        all.addAll(ids(second));
        all.addAll(ids(third));
        assertThat(all).containsExactlyInAnyOrder("p1", "p2", "p3", "p4", "p5", "p6", "p7");
    }

    @Test
    void walksDescending() {
        // size 2 puts the boundary between p4 and p3, both 30; ties break on the id, descending
        final List<List<String>> pages = new ArrayList<>();
        Page<Person> page = service.page(collection(Person.class).orderByDesc(Person_.age), 2);
        pages.add(ids(page));
        while (page.hasNext()) {
            page = service.page(collection(Person.class).orderByDesc(Person_.age), 2, page.nextPageToken().get());
            pages.add(ids(page));
        }

        assertThat(pages).containsExactly(
            List.of("p7", "p6"), List.of("p5", "p4"), List.of("p3", "p2"), List.of("p1"));
    }

    @Test
    void lastPageHasNoNext() {
        final Page<Person> last = service.page(byAge(), 7);

        assertThat(last.getItems()).hasSize(7);
        assertThat(last.hasNext()).isFalse();
        assertThat(last.nextPageToken()).isEmpty();
        assertThatThrownBy(last::next).isInstanceOf(NoSuchElementException.class);
    }

    @Test
    void tokenResumesFromAFreshService() {
        final String token = service.page(byAge(), 3).nextPageToken().orElseThrow();

        final PersistenceService fresh = createService(firestore);
        final Page<Person> second = fresh.page(byAge(), 3, token);

        assertThat(ids(second)).containsExactly("p4", "p5", "p6");
        assertThat(second.getItems().get(0).getName()).isEqualTo("name-p4");
    }

    @Test
    void tokenForOtherOrderingRejected() {
        final String token = service.page(byAge(), 3).nextPageToken().orElseThrow();

        assertThatThrownBy(() -> service.page(collection(Person.class).orderByDesc(Person_.age), 3, token))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("Page token does not match the query's ordering");
        assertThatThrownBy(() -> service.page(collection(Person.class).orderBy(Person_.name), 3, token))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("Page token does not match the query's ordering");
    }

    @Test
    void pagesProjection() {
        final Page<PersonSummary> first =
            service.page(collection(Person.class).orderBy(Person_.age).project(PersonSummary.class), 3);
        assertThat(first.getItems()).containsExactly(
            new PersonSummary("name-p1", 20), new PersonSummary("name-p2", 30), new PersonSummary("name-p3", 30));

        final Page<PersonSummary> second = service.page(
            collection(Person.class).orderBy(Person_.age).project(PersonSummary.class), 3,
            first.nextPageToken().orElseThrow());
        assertThat(second.getItems()).containsExactly(
            new PersonSummary("name-p4", 30), new PersonSummary("name-p5", 40), new PersonSummary("name-p6", 50));
        assertThat(second.next().getItems()).containsExactly(new PersonSummary("name-p7", 60));
    }

    @Test
    void selectWithoutOrderFieldStillPages() {
        final List<Person> all = new ArrayList<>();
        Page<Person> page = service.page(collection(Person.class).select(Person_.name).orderBy(Person_.age), 3);
        all.addAll(page.getItems());
        while (page.hasNext()) {
            page = page.next();
            all.addAll(page.getItems());
        }

        assertThat(all).extracting(Person::getPersonId)
            .containsExactly("p1", "p2", "p3", "p4", "p5", "p6", "p7");
        assertThat(all).extracting(Person::getAge).containsExactly(20, 30, 30, 30, 40, 50, 60);
        // fields neither selected nor ordered on are not fetched
        assertThat(all).extracting(Person::getTags).containsOnlyNulls();
    }

    @Test
    void collectionGroupPages() {
        employee("e1", "p1", 1000);
        employee("e2", "p2", 1000);
        employee("e3", "p1", 2000);
        employee("e4", "p2", 500);
        employee("e5", "p1", 1000);

        final List<String> ids = new ArrayList<>();
        Page<Employee> page = service.page(collectionGroup(Employee.class).orderBy(Employee_.salary), 2);
        ids.addAll(page.getItems().stream().map(Employee::getEmployeeId).collect(Collectors.toList()));
        while (page.hasNext()) {
            page = service.page(collectionGroup(Employee.class).orderBy(Employee_.salary), 2,
                page.nextPageToken().orElseThrow());
            ids.addAll(page.getItems().stream().map(Employee::getEmployeeId).collect(Collectors.toList()));
        }

        // equal salaries tie-break on the full document path: person/p1/... before person/p2/...
        assertThat(ids).containsExactly("e4", "e1", "e5", "e2", "e3");
    }

    @Test
    void builderChangedAfterPageKeepsTheOriginalQuery() {
        final Query<Person> query = byAge();
        final Page<Person> first = service.page(query, 3);
        query.whereEqualTo(Person_.age, 30).orderBy(Person_.name);

        assertThat(ids(first.next())).containsExactly("p4", "p5", "p6");
    }

    @Test
    void pagesByDocumentIdAscendingAndDescending() {
        assertThat(walk(() -> collection(Person.class).orderBy("__name__"), 3))
            .containsExactly(List.of("p1", "p2", "p3"), List.of("p4", "p5", "p6"), List.of("p7"));
        // the emulator rejects a descending scan of the whole key range, so the descending walk has a filter
        assertThat(walk(() -> collection(Person.class).whereArrayContains("tags", "t").orderByDesc("__name__"), 3))
            .containsExactly(List.of("p7", "p6", "p5"), List.of("p4", "p3", "p2"), List.of("p1"));
        // next() as well as tokens
        final Page<Person> first = service.page(
            collection(Person.class).whereArrayContains("tags", "t").orderByDesc("__name__"), 4);
        assertThat(ids(first.next())).containsExactly("p3", "p2", "p1");
    }

    private List<List<String>> walk(final Supplier<Query<Person>> query, final int size) {
        final List<List<String>> pages = new ArrayList<>();
        Page<Person> page = service.page(query.get(), size);
        pages.add(ids(page));
        while (page.hasNext()) {
            page = service.page(query.get(), size, page.nextPageToken().orElseThrow());
            pages.add(ids(page));
        }
        return pages;
    }

    @Test
    void mappingFailureIsPersistenceException() throws Exception {
        firestore.document("person/p0").set(Map.of("name", "name-p0", "age", "not a number")).get();

        assertThatThrownBy(() -> service.page(collection(Person.class).orderBy(Person_.name), 3))
            .isInstanceOf(PersistenceException.class);
    }

    @Test
    void listOrderingValueIsPersistenceException() {
        assertThatThrownBy(() -> service.page(collection(Person.class).orderBy(Person_.tags), 3))
            .isInstanceOf(PersistenceException.class)
            .hasMessageContaining("'tags'");
    }
}
