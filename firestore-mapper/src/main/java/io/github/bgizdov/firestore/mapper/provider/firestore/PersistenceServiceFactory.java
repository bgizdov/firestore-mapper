package io.github.bgizdov.firestore.mapper.provider.firestore;

import com.google.cloud.firestore.Firestore;
import io.github.bgizdov.firestore.mapper.PersistenceService;

import java.util.Objects;

public final class PersistenceServiceFactory {

    private PersistenceServiceFactory() {
    }

    /** A service with the default settings: no naming strategy and no collection prefix. */
    public static PersistenceService create(final Firestore firestore) {
        return create(firestore, PersistenceConfig.builder().build());
    }

    /** A service with the given settings. */
    public static PersistenceService create(final Firestore firestore, final PersistenceConfig config) {
        Objects.requireNonNull(config, "config");
        return new PersistenceServiceImpl(firestore, config.getNamingStrategy(), config.getCollectionPrefix());
    }
}
