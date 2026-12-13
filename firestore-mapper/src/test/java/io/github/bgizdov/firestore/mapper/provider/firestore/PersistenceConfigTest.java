package io.github.bgizdov.firestore.mapper.provider.firestore;

import io.github.bgizdov.firestore.mapper.util.PropertyNamingStrategies;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PersistenceConfigTest {

    @Test
    void defaultsAreNoStrategyAndNoPrefix() {
        final PersistenceConfig config = PersistenceConfig.builder().build();

        assertThat(config.getNamingStrategy()).isSameAs(PropertyNamingStrategies.NONE);
        assertThat(config.getCollectionPrefix()).isEmpty();
    }

    @Test
    void holdsWhatTheBuilderWasGiven() {
        final PersistenceConfig config = PersistenceConfig.builder()
                .namingStrategy(PropertyNamingStrategies.SNAKE_CASE)
                .collectionPrefix("fu_")
                .build();

        assertThat(config.getNamingStrategy()).isSameAs(PropertyNamingStrategies.SNAKE_CASE);
        assertThat(config.getCollectionPrefix()).isEqualTo("fu_");
    }

    @Test
    void rejectsNulls() {
        assertThatThrownBy(() -> PersistenceConfig.builder().namingStrategy(null))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("namingStrategy");
        assertThatThrownBy(() -> PersistenceConfig.builder().collectionPrefix(null))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("collectionPrefix");
    }

    @Test
    void equalConfigsAreEqual() {
        final PersistenceConfig one = PersistenceConfig.builder().collectionPrefix("fu_")
                .namingStrategy(PropertyNamingStrategies.SNAKE_CASE).build();
        final PersistenceConfig two = PersistenceConfig.builder().namingStrategy(PropertyNamingStrategies.SNAKE_CASE)
                .collectionPrefix("fu_").build();

        assertThat(one).isEqualTo(two).hasSameHashCodeAs(two);
        assertThat(one).isNotEqualTo(PersistenceConfig.builder().build());
        assertThat(one).isNotEqualTo(PersistenceConfig.builder().namingStrategy(PropertyNamingStrategies.SNAKE_CASE).build());
        assertThat(one).isNotEqualTo(null);
        assertThat(one.toString()).contains("fu_");
    }
}
