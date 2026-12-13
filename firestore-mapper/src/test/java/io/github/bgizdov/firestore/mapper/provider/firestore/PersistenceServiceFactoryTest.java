package io.github.bgizdov.firestore.mapper.provider.firestore;

import io.github.bgizdov.firestore.mapper.PersistenceService;
import io.github.bgizdov.firestore.mapper.util.PropertyNamingStrategies;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PersistenceServiceFactoryTest {

    @AfterEach
    void restoreDefaults() {
        PersistenceServiceFactory.create(null);
    }

    @Test
    void hasExactlyTheTwoCreateMethods() {
        final Method[] methods = Arrays.stream(PersistenceServiceFactory.class.getDeclaredMethods())
                .filter(m -> Modifier.isPublic(m.getModifiers()))
                .toArray(Method[]::new);

        assertThat(methods).extracting(Method::getName).containsOnly("create");
        assertThat(methods).extracting(m -> Arrays.stream(m.getParameterTypes()).map(Class::getSimpleName).toList())
                .containsExactlyInAnyOrder(java.util.List.of("Firestore"), java.util.List.of("Firestore", "PersistenceConfig"));
    }

    @Test
    void createsAPlainService() {
        final PersistenceService service = PersistenceServiceFactory.create(null);

        assertThat(service).isInstanceOf(PersistenceServiceImpl.class);
        assertThat(EntityHelper.INSTANCE.getPropertyNamingStrategy()).isSameAs(PropertyNamingStrategies.NONE);
    }

    @Test
    void createsAServiceFromAConfig() {
        final PersistenceService service = PersistenceServiceFactory.create(null, PersistenceConfig.builder()
                .namingStrategy(PropertyNamingStrategies.SNAKE_CASE).collectionPrefix("fu_").build());

        assertThat(service).isInstanceOf(PersistenceServiceImpl.class);
        assertThat(EntityHelper.INSTANCE.getPropertyNamingStrategy()).isSameAs(PropertyNamingStrategies.SNAKE_CASE);
    }

    @Test
    void aPlainServiceDoesNotKeepTheSettingsOfAnEarlierOne() {
        PersistenceServiceFactory.create(null, PersistenceConfig.builder()
                .namingStrategy(PropertyNamingStrategies.SNAKE_CASE).build());
        PersistenceServiceFactory.create(null);

        assertThat(EntityHelper.INSTANCE.getPropertyNamingStrategy()).isSameAs(PropertyNamingStrategies.NONE);
    }

    @Test
    void rejectsANullConfig() {
        assertThatThrownBy(() -> PersistenceServiceFactory.create(null, null))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("config");
    }
}
