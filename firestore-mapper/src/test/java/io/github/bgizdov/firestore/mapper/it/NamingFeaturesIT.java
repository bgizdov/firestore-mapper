package io.github.bgizdov.firestore.mapper.it;

import static io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder.collection;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.cloud.firestore.Firestore;
import io.github.bgizdov.firestore.mapper.PersistenceService;
import io.github.bgizdov.firestore.mapper.exception.OptimisticLockException;
import io.github.bgizdov.firestore.mapper.it.entity.Dimensions;
import io.github.bgizdov.firestore.mapper.it.entity.SnakeMetric;
import io.github.bgizdov.firestore.mapper.it.entity.SnakeMetricView;
import io.github.bgizdov.firestore.mapper.it.entity.SnakeMetric_;
import io.github.bgizdov.firestore.mapper.provider.firestore.PersistenceServiceFactory;
import io.github.bgizdov.firestore.mapper.query.Aggregation;
import io.github.bgizdov.firestore.mapper.query.AggregationResult;
import io.github.bgizdov.firestore.mapper.query.Page;
import io.github.bgizdov.firestore.mapper.util.PropertyNamingStrategies;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The 2.2.0 features under SNAKE_CASE. The mapping of a class is cached with the strategy in force when it is first
 * used, so this IT has its own fixture classes (SnakeMetric) and puts the defaults back afterwards.
 */
class NamingFeaturesIT extends EmulatorTestSupport {

    private static final String PKG = "io.github.bgizdov.firestore.mapper.it.entity";

    @Override
    protected PersistenceService createService(final Firestore firestore) {
        return PersistenceServiceFactory.create(firestore, PropertyNamingStrategies.SNAKE_CASE, PKG);
    }

    @AfterEach
    void restoreDefaults() {
        PersistenceServiceFactory.create(firestore, "", PropertyNamingStrategies.NONE, PKG);
    }

    private void metric(final String id, final String firstName, final int score) {
        final SnakeMetric m = new SnakeMetric();
        m.setId(id);
        m.setFirstName(firstName);
        m.setScoreValue(score);
        m.setBoxSize(new Dimensions(2, 3, "cm"));
        service.create(m);
    }

    @Test
    void storedKeysAreSnakeCase() {
        metric("m1", "Ann", 10);

        final Map<String, Object> raw = rawDocument("snake_metric/m1");

        assertThat(raw).containsOnlyKeys("id", "first_name", "score_value", "box_size");
        assertThat(raw.get("first_name")).isEqualTo("Ann");
        assertThat(raw.get("score_value")).isEqualTo(10L);
        assertThat(raw.get("box_size")).asInstanceOf(InstanceOfAssertFactories.MAP)
            .containsOnlyKeys("width", "height", "unit")
            .containsEntry("unit", "cm");
    }

    @Test
    void projectionUsesStoredNames() {
        metric("m1", "Ann", 10);
        metric("m2", "Bob", 20);

        final List<SnakeMetricView> views = service.find(
            collection(SnakeMetric.class).orderBy(SnakeMetric_.scoreValue).project(SnakeMetricView.class));

        assertThat(views).containsExactly(new SnakeMetricView("Ann", 10), new SnakeMetricView("Bob", 20));
    }

    @Test
    void aggregationUsesStoredNames() {
        metric("m1", "Ann", 10);
        metric("m2", "Bob", 20);
        metric("m3", "Cid", 30);

        assertThat(service.sum(collection(SnakeMetric.class), SnakeMetric_.scoreValue)).isEqualTo(60L);
        assertThat(service.average(collection(SnakeMetric.class), SnakeMetric_.scoreValue))
            .isEqualTo(Optional.of(20.0));
        final Aggregation<SnakeMetric, Long> count = Aggregation.count();
        final Aggregation<SnakeMetric, Number> sum = Aggregation.sum(SnakeMetric_.scoreValue);
        final AggregationResult result = service.aggregate(collection(SnakeMetric.class), count, sum);
        assertThat(result.get(count)).isEqualTo(3L);
        assertThat(result.get(sum)).isEqualTo(60L);
    }

    @Test
    void pageOrdersByStoredName() {
        metric("m1", "Ann", 30);
        metric("m2", "Bob", 10);
        metric("m3", "Cid", 20);

        final Page<SnakeMetric> first = service.page(collection(SnakeMetric.class).orderBy(SnakeMetric_.scoreValue), 2);
        assertThat(first.getItems()).extracting(SnakeMetric::getId).containsExactly("m2", "m3");
        assertThat(first.hasNext()).isTrue();

        final Page<SnakeMetric> second = service.page(collection(SnakeMetric.class).orderBy(SnakeMetric_.scoreValue), 2,
            first.nextPageToken().orElseThrow());
        assertThat(second.getItems()).extracting(SnakeMetric::getId).containsExactly("m1");
        assertThat(second.hasNext()).isFalse();
    }

    @Test
    void versionWorksWithSnakeCase() {
        metric("m1", "Ann", 10);
        final SnakeMetric read = service.findById(collection(SnakeMetric.class).withId("m1")).orElseThrow();
        assertThat(read.getVersion()).isNotNull();
        assertThat(rawDocument("snake_metric/m1")).doesNotContainKey("version");

        read.setFirstName("Anna");
        service.set(read);

        assertThat(rawDocument("snake_metric/m1")).containsEntry("first_name", "Anna")
            .doesNotContainKey("firstName").doesNotContainKey("version");
        assertThat(read.getVersion()).isNotNull();

        final SnakeMetric stale = new SnakeMetric();
        stale.setId("m1");
        stale.setFirstName("Zed");
        stale.setVersion(Instant.EPOCH.plusSeconds(1));
        assertThatThrownBy(() -> service.set(stale)).isInstanceOf(OptimisticLockException.class);
    }
}
