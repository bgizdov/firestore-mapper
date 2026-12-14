package io.github.bgizdov.firestore.mapper.examples.docs;

import static io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder.collection;

import com.google.cloud.firestore.Firestore;
import io.github.bgizdov.firestore.mapper.PersistenceService;
import io.github.bgizdov.firestore.mapper.examples.entity.Person;
import io.github.bgizdov.firestore.mapper.examples.entity.Person_;
import io.github.bgizdov.firestore.mapper.query.Query;
import io.github.bgizdov.firestore.mapper.provider.firestore.PersistenceConfig;
import io.github.bgizdov.firestore.mapper.provider.firestore.PersistenceServiceFactory;
import io.github.bgizdov.firestore.mapper.util.PropertyNamingStrategies;
import java.util.List;

public class NamingExamples {

    public PersistenceService withStrategy(final Firestore firestore) {
        // tag::strategy[]
        final PersistenceService service = PersistenceServiceFactory.create(
            firestore,
            PersistenceConfig.builder()
                .namingStrategy(PropertyNamingStrategies.SNAKE_CASE)
                .build());
        // end::strategy[]
        return service;
    }

    public PersistenceService withPrefixAndStrategy(final Firestore firestore) {
        // tag::prefix[]
        final PersistenceService service = PersistenceServiceFactory.create(
            firestore,
            PersistenceConfig.builder()
                .collectionPrefix("fu_")
                .namingStrategy(PropertyNamingStrategies.SNAKE_CASE)
                .build());
        // end::prefix[]
        return service;
    }

    public List<Person> twoServices(final Firestore firestore) {
        // tag::two-services[]
        final PersistenceService plain = PersistenceServiceFactory.create(firestore);
        final PersistenceService prefixed = PersistenceServiceFactory.create(
            firestore,
            PersistenceConfig.builder()
                .collectionPrefix("fu_")
                .namingStrategy(PropertyNamingStrategies.SNAKE_CASE)
                .build());

        final Query<Person> recent = collection(Person.class).orderByDesc(Person_.lastModified).limit(10);
        final List<Person> fromPerson = plain.find(recent);      // person, ordered by lastModified
        final List<Person> fromFuPerson = prefixed.find(recent); // fu_person, ordered by last_modified
        // end::two-services[]
        return List.of(fromPerson, fromFuPerson).stream().flatMap(List::stream).toList();
    }
}
