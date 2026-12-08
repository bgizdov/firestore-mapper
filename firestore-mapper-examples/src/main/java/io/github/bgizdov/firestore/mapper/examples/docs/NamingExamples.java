package io.github.bgizdov.firestore.mapper.examples.docs;

import com.google.cloud.firestore.Firestore;
import io.github.bgizdov.firestore.mapper.PersistenceService;
import io.github.bgizdov.firestore.mapper.provider.firestore.PersistenceServiceFactory;
import io.github.bgizdov.firestore.mapper.util.PropertyNamingStrategies;

public class NamingExamples {

    public PersistenceService withStrategy(final Firestore firestore) {
        // tag::strategy[]
        final PersistenceService service = PersistenceServiceFactory.create(
            firestore,
            PropertyNamingStrategies.SNAKE_CASE,
            "io.github.bgizdov.firestore.mapper.examples.entity");
        // end::strategy[]
        return service;
    }

    public PersistenceService withPrefixAndStrategy(final Firestore firestore) {
        // tag::prefix[]
        final PersistenceService service = PersistenceServiceFactory.create(
            firestore,
            "fu_",
            PropertyNamingStrategies.SNAKE_CASE,
            "io.github.bgizdov.firestore.mapper.examples.entity");
        // end::prefix[]
        return service;
    }
}
