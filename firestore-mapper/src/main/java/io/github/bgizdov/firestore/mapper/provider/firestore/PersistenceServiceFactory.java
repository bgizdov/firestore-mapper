package io.github.bgizdov.firestore.mapper.provider.firestore;

import com.google.cloud.firestore.Firestore;
import io.github.bgizdov.firestore.mapper.PersistenceService;
import io.github.bgizdov.firestore.mapper.metadata.MetadataProcessor;
import io.github.bgizdov.firestore.mapper.util.PropertyNamingStrategy;

public final class PersistenceServiceFactory {

    public static PersistenceService create(final Firestore firestore, final String... basePackages) {
        MetadataProcessor.init(basePackages);
        final PersistenceServiceImpl persistenceService = new PersistenceServiceImpl(firestore);
        PersistenceService.init();
        return persistenceService;
    }

    public static PersistenceService create(final Firestore firestore, PropertyNamingStrategy namingStrategy, final String... basePackages) {
        MetadataProcessor.init(basePackages);
        final PersistenceServiceImpl persistenceService = new PersistenceServiceImpl(firestore, namingStrategy);
        PersistenceService.init();
        return persistenceService;
    }

    public static PersistenceService create(final Firestore firestore, String collectionNamePrefix, PropertyNamingStrategy namingStrategy, final String... basePackages) {
        MetadataProcessor.init(basePackages);
        final PersistenceServiceImpl persistenceService = new PersistenceServiceImpl(firestore, namingStrategy, collectionNamePrefix);
        PersistenceService.init();
        return persistenceService;
    }

}
