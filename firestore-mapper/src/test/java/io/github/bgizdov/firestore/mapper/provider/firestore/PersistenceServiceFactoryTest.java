package io.github.bgizdov.firestore.mapper.provider.firestore;

import io.github.bgizdov.firestore.mapper.PersistenceService;
import io.github.bgizdov.firestore.mapper.util.PropertyNamingStrategies;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PersistenceServiceFactoryTest {

    @AfterEach
    void restoreDefaults() {
        PersistenceServiceFactory.create(null, "", PropertyNamingStrategies.NONE);
    }

    @Test
    void createsAServiceWithoutPackages() {
        final PersistenceService service = PersistenceServiceFactory.create(null);

        assertThat(service).isInstanceOf(PersistenceServiceImpl.class);
    }

    @Test
    void createsAServiceWithANamingStrategyAndNoPackages() {
        final PersistenceService service = PersistenceServiceFactory.create(null, PropertyNamingStrategies.SNAKE_CASE);

        assertThat(service).isInstanceOf(PersistenceServiceImpl.class);
        assertThat(EntityHelper.INSTANCE.getPropertyNamingStrategy()).isSameAs(PropertyNamingStrategies.SNAKE_CASE);
    }
}
