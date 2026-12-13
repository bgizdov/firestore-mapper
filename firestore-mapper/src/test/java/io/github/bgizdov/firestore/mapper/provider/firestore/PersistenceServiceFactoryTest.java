package io.github.bgizdov.firestore.mapper.provider.firestore;

import io.github.bgizdov.firestore.mapper.PersistenceService;
import io.github.bgizdov.firestore.mapper.util.PropertyNamingStrategies;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PersistenceServiceFactoryTest {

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
        assertThat(((PersistenceServiceImpl) service).getConfig()).isEqualTo(PersistenceConfig.builder().build());
    }

    @Test
    void createsAServiceFromAConfig() {
        final PersistenceConfig config = PersistenceConfig.builder()
                .namingStrategy(PropertyNamingStrategies.SNAKE_CASE).collectionPrefix("fu_").build();
        final PersistenceService service = PersistenceServiceFactory.create(null, config);

        assertThat(service).isInstanceOf(PersistenceServiceImpl.class);
        assertThat(((PersistenceServiceImpl) service).getConfig()).isSameAs(config);
    }

    /** Settings belong to the service: creating another service changes nothing for an earlier one. */
    @Test
    void eachServiceKeepsItsOwnSettings() {
        final PersistenceConfig snake = PersistenceConfig.builder()
                .namingStrategy(PropertyNamingStrategies.SNAKE_CASE).collectionPrefix("fu_").build();
        final PersistenceService first = PersistenceServiceFactory.create(null, snake);
        final PersistenceService second = PersistenceServiceFactory.create(null);

        assertThat(((PersistenceServiceImpl) first).getConfig()).isSameAs(snake);
        assertThat(((PersistenceServiceImpl) second).getConfig().getNamingStrategy())
                .isSameAs(PropertyNamingStrategies.NONE);
        assertThat(((PersistenceServiceImpl) second).getConfig().getCollectionPrefix()).isEmpty();
    }

    /** No process-wide settings remain to be changed by the factory. */
    @Test
    void entityHelperHasNoSharedInstanceOrSettings() {
        assertThat(Arrays.stream(EntityHelper.class.getDeclaredFields()).map(java.lang.reflect.Field::getName))
                .doesNotContain("INSTANCE");
        assertThat(Arrays.stream(EntityHelper.class.getMethods()).map(Method::getName))
                .doesNotContain("getPropertyNamingStrategy", "setPropertyNamingStrategy", "setCollectionNamePrefix");
        assertThat(Arrays.stream(EntityHelperImpl.class.getMethods()).map(Method::getName))
                .doesNotContain("getPropertyNamingStrategy", "setPropertyNamingStrategy", "setCollectionNamePrefix");
    }

    @Test
    void rejectsANullConfig() {
        assertThatThrownBy(() -> PersistenceServiceFactory.create(null, null))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("config");
    }
}
