package io.github.bgizdov.firestore.mapper.examples;

import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.FirestoreOptions;
import io.github.bgizdov.firestore.mapper.PersistenceService;
import io.github.bgizdov.firestore.mapper.examples.entity.Person;
import io.github.bgizdov.firestore.mapper.examples.entity.Person_;
import io.github.bgizdov.firestore.mapper.provider.firestore.PersistenceServiceFactory;
import io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder;

import java.util.List;

public class QuickStart {

    public static void main(final String[] args) {
        // tag::quickstart[]
        final Firestore firestore = FirestoreOptions.getDefaultInstance().getService();
        final PersistenceService service = PersistenceServiceFactory.create(firestore, "io.github.bgizdov.firestore.mapper.examples.entity");

        final Person person = new Person();
        person.setName("Rohit");
        person.setAge(30);
        service.create(person);

        final List<Person> adults = service.find(QueryBuilder.collection(Person.class).whereGreaterThan(Person_.age, 18));
        System.out.println(adults);
        // end::quickstart[]
    }
}
