package io.github.bgizdov.firestore.mapper.it;

import static io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder.collection;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.bgizdov.firestore.mapper.it.entity.Person;
import io.github.bgizdov.firestore.mapper.it.entity.PersonSummary;
import io.github.bgizdov.firestore.mapper.it.entity.Person_;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProjectionIT extends EmulatorTestSupport {

    private void person(final String id, final String name, final int age) {
        final Person p = new Person();
        p.setPersonId(id);
        p.setName(name);
        p.setAge(age);
        p.setTags(List.of("t"));
        service.create(p);
    }

    @Test
    void projectsPersonsIntoSummaries() {
        person("p1", "Ann", 20);
        person("p2", "Bob", 30);
        person("p3", "Cid", 40);

        final List<PersonSummary> result = service.find(
            collection(Person.class).whereGreaterThan(Person_.age, 20).orderByDesc(Person_.age)
                .project(PersonSummary.class));

        assertThat(result).containsExactly(new PersonSummary("Cid", 40), new PersonSummary("Bob", 30));
    }

    @Test
    void projectionFetchesOnlySelectedFields() {
        person("p1", "Ann", 20);

        final List<java.util.Map<String, Object>> raw = new java.util.ArrayList<>();
        try {
            firestore.collection("person").select("name", "age").get().get().getDocuments()
                .forEach(d -> raw.add(d.getData()));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        assertThat(raw.get(0)).containsOnlyKeys("name", "age");

        assertThat(service.find(collection(Person.class).project(PersonSummary.class)))
            .containsExactly(new PersonSummary("Ann", 20));
    }
}
