package io.github.bgizdov.firestore.mapper.examples.docs;

import com.google.cloud.NoCredentials;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.FirestoreOptions;
import io.github.bgizdov.firestore.mapper.PersistenceService;
import io.github.bgizdov.firestore.mapper.examples.entity.Person;
import io.github.bgizdov.firestore.mapper.provider.firestore.PersistenceServiceFactory;
import io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder;

import java.util.Optional;

public class GettingStartedExamples {

    public PersistenceService createService() {
        // tag::create-service[]
        final Firestore firestore = FirestoreOptions.getDefaultInstance().getService();
        final PersistenceService service = PersistenceServiceFactory.create(firestore, "io.github.bgizdov.firestore.mapper.examples.entity");
        // end::create-service[]
        return service;
    }

    public Optional<Person> saveAndRead(final PersistenceService service) {
        // tag::create-and-find[]
        final Person person = new Person();
        person.setName("Ada");
        person.setAge(36);
        final Person created = service.create(person);

        final Optional<Person> found = service.findById(
                QueryBuilder.collection(Person.class).withId(created.getPersonId()));
        // end::create-and-find[]
        return found;
    }

    public PersistenceService createServiceForEmulator(final String emulatorHost) {
        // tag::emulator[]
        final Firestore firestore = FirestoreOptions.newBuilder()
                .setProjectId("demo-project")
                .setHost(emulatorHost) // for example "localhost:8080"
                .setCredentials(NoCredentials.getInstance())
                .build()
                .getService();
        final PersistenceService service = PersistenceServiceFactory.create(firestore, "io.github.bgizdov.firestore.mapper.examples.entity");
        // end::emulator[]
        return service;
    }
}
