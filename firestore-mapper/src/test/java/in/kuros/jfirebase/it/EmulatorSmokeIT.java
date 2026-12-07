package in.kuros.jfirebase.it;

import static org.assertj.core.api.Assertions.assertThat;

import in.kuros.jfirebase.it.entity.Person;
import in.kuros.jfirebase.provider.firebase.query.QueryBuilder;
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
