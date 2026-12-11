package io.github.bgizdov.firestore.mapper.query;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.cloud.firestore.AggregateField;
import io.github.bgizdov.firestore.mapper.it.entity.Account;
import io.github.bgizdov.firestore.mapper.it.entity.Person;
import io.github.bgizdov.firestore.mapper.it.entity.Product;
import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.provider.firestore.EntityHelper;
import io.github.bgizdov.firestore.mapper.provider.firestore.PersistenceServiceFactory;
import io.github.bgizdov.firestore.mapper.util.PropertyNamingStrategies;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.Map;

class AggregationTest {

    @AfterEach
    void restoreNaming() {
        EntityHelper.INSTANCE.setPropertyNamingStrategy(null);
    }

    private static <T, V extends Number> Attribute<T, V> attr(final Class<T> type, final String name) {
        return new Attribute<>() {
            @Override
            public Field getField() {
                try {
                    return type.getDeclaredField(name);
                } catch (final NoSuchFieldException e) {
                    throw new IllegalStateException(e);
                }
            }

            @Override
            public Class<T> getDeclaringType() {
                return type;
            }

            @Override
            public String getName() {
                return name;
            }
        };
    }

    @Test
    void zeroAggregationsRejected() {
        final var service = PersistenceServiceFactory.create(null, "io.github.bgizdov.firestore.mapper.it.entity");
        assertThatThrownBy(() -> service.aggregate(null))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @SuppressWarnings("unchecked")
    void sixAggregationsRejected() {
        final var service = PersistenceServiceFactory.create(null, "io.github.bgizdov.firestore.mapper.it.entity");
        final Aggregation<Product, ?>[] six = new Aggregation[] {
            Aggregation.count(),
            Aggregation.sum(attr(Product.class, "stock")),
            Aggregation.sum(attr(Product.class, "rating")),
            Aggregation.average(attr(Product.class, "stock")),
            Aggregation.average(attr(Product.class, "rating")),
            Aggregation.sum(attr(Product.class, "weight"))};
        assertThatThrownBy(() -> service.aggregate(null, six)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void convertedAttributeRejected() {
        final Attribute<Product, Number> price = attr(Product.class, "price");
        assertThatThrownBy(() -> Aggregation.sum(price))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("price");
        assertThatThrownBy(() -> Aggregation.average(price))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("price");
    }

    @Test
    void versionAttributeRejected() {
        final Attribute<Account, Number> version = attr(Account.class, "version");
        assertThatThrownBy(() -> Aggregation.sum(version))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("version is the @Version of Account and is not stored");
        assertThatThrownBy(() -> Aggregation.average(version))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("version is the @Version of Account and is not stored");
    }

    @Test
    void storedNameUsesNamingStrategy() {
        final Attribute<Person, Number> attribute = attr(Person.class, "lastModified");
        assertThat(Aggregation.sum(attribute).storedName()).isEqualTo("lastModified");
        EntityHelper.INSTANCE.setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);
        assertThat(Aggregation.sum(attribute).storedName()).isEqualTo("last_modified");
        assertThat(Aggregation.average(attribute).toAggregateField())
            .isEqualTo(AggregateField.average("last_modified"));
    }

    @Test
    void unrequestedAggregationRejectedAndEqualOnesShareValue() {
        final Attribute<Person, Number> age = attr(Person.class, "age");
        final AggregationResult result = new AggregationResult(Map.of(Aggregation.sum(age), 5L));
        assertThat(result.<Number>get(Aggregation.sum(age))).isEqualTo(5L);
        assertThatThrownBy(() -> result.get(Aggregation.average(age))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> result.get(Aggregation.count())).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void publicSurfaceIsMinimal() {
        final var allowed = java.util.Set.of("count", "sum", "average", "equals", "hashCode", "toString");
        for (final var m : Aggregation.class.getDeclaredMethods()) {
            if (java.lang.reflect.Modifier.isPublic(m.getModifiers())) {
                assertThat(allowed).as(m.toString()).contains(m.getName());
            }
        }
        assertThat(AggregationResult.class.getConstructors()).isEmpty();
        for (final var m : AggregationResult.class.getDeclaredMethods()) {
            if (java.lang.reflect.Modifier.isPublic(m.getModifiers())) {
                assertThat(m.getName()).isEqualTo("get");
            }
        }
    }

    @Test
    void nullAggregationRejectedWithMessage() {
        final AggregationResult result = new AggregationResult(Map.of());
        assertThatThrownBy(() -> result.get(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("aggregation");
    }
}
