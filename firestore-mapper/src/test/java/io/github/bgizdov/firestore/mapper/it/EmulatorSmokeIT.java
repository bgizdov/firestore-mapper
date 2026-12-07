package io.github.bgizdov.firestore.mapper.it;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.bgizdov.firestore.mapper.it.entity.Person;
import io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder;
import org.junit.jupiter.api.Test;

class EmulatorSmokeIT extends EmulatorTestSupport {

    @Test
    void createsAndReadsBackThroughTheEmulator() {
        Person p = new Person();
        p.setPersonId("p1");
        p.setName("Ada");
        service.create(p);

        assertThat(rawDocument("person/p1")).containsEntry("name", "Ada");
        assertThat(service.findById(QueryBuilder.collection(Person.class).withId("p1")))
            .get().extracting(Person::getName).isEqualTo("Ada");
    }

    @Test
    void startsEachTestWithAnEmptyDatabase() {
        assertThat(rawDocument("person/p1")).isNull();
    }
}
