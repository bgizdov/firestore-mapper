package io.github.bgizdov.firestore.mapper.examples.docs;

import com.google.cloud.firestore.Firestore;
import io.github.bgizdov.firestore.mapper.PersistenceService;
import io.github.bgizdov.firestore.mapper.provider.firestore.PersistenceConfig;
import io.github.bgizdov.firestore.mapper.provider.firestore.PersistenceServiceFactory;
import io.github.bgizdov.firestore.mapper.util.PropertyNamingStrategies;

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
}
