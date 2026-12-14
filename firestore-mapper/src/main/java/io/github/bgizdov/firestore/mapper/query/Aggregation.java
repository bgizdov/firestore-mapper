package io.github.bgizdov.firestore.mapper.query;

import com.google.cloud.firestore.AggregateField;
import com.google.cloud.firestore.AggregateQuerySnapshot;
import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.Attributes;
import io.github.bgizdov.firestore.mapper.util.AggregationAccess;
import io.github.bgizdov.firestore.mapper.util.BeanMapper;
import io.github.bgizdov.firestore.mapper.util.ClassMapper;
import io.github.bgizdov.firestore.mapper.util.PropertyNamingStrategy;

import java.util.Map;

import java.util.Objects;
import java.util.Optional;

/**
 * A server-side aggregation over a query, built from generated metadata attributes.
 * Pass up to five of them to {@code PersistenceService.aggregate} and read the values from the
 * returned {@link AggregationResult}. The stored field name comes from the naming strategy of the
 * service that runs it.
 *
 * @param <T> the entity type
 * @param <R> the type of the aggregated value
 */
public final class Aggregation<T, R> {

    private enum Kind { COUNT, SUM, AVERAGE }

    static {
        AggregationAccess.Holder.install(new AggregationAccess() {
            @Override
            public AggregateField field(final Aggregation<?, ?> a, final PropertyNamingStrategy strategy) {
                return a.toAggregateField(strategy);
            }

            @Override
            public Object read(final Aggregation<?, ?> a, final AggregateQuerySnapshot snapshot,
                               final PropertyNamingStrategy strategy) {
                return a.read(snapshot, strategy);
            }

            @Override
            public AggregationResult result(final Map<Aggregation<?, ?>, Object> values) {
                return new AggregationResult(values);
            }
        });
    }

    private final Kind kind;
    private final Attribute<T, ? extends Number> attribute;

    private Aggregation(final Kind kind, final Attribute<T, ? extends Number> attribute) {
        this.kind = kind;
        this.attribute = attribute;
    }

    /** The number of documents matching the query. */
    public static <T> Aggregation<T, Long> count() {
        return new Aggregation<>(Kind.COUNT, null);
    }

    /**
     * The sum of a numeric attribute: a {@code Long} for integer values, a {@code Double} otherwise,
     * and {@code 0L} when no document matches.
     *
     * @throws IllegalArgumentException if the attribute is declared with {@code @Convert} or is the {@code @Version}
     */
    public static <T> Aggregation<T, Number> sum(final Attribute<T, ? extends Number> attribute) {
        return new Aggregation<>(Kind.SUM, checked(attribute));
    }

    /**
     * The average of a numeric attribute, empty when no document matches.
     *
     * @throws IllegalArgumentException if the attribute is declared with {@code @Convert} or is the {@code @Version}
     */
    public static <T> Aggregation<T, Optional<Double>> average(final Attribute<T, ? extends Number> attribute) {
        return new Aggregation<>(Kind.AVERAGE, checked(attribute));
    }

    private static <T> Attribute<T, ? extends Number> checked(final Attribute<T, ? extends Number> attribute) {
        Attributes.requireFilled(attribute);
        final BeanMapper<T> mapper = ClassMapper.getBeanMapper(attribute.getDeclaringType());
        mapper.requireNotVersion(attribute.getName());
        final boolean converted = mapper.converterFor(attribute.getName()).isPresent();
        if (converted) {
            throw new IllegalArgumentException("Cannot aggregate field '" + attribute.getName() + "' of "
                    + attribute.getDeclaringType().getName() + ": it is declared with @Convert,"
                    + " so the stored value is not the Java value");
        }
        return attribute;
    }

    /** The stored field name under the executing service's naming strategy; null for a count. */
    String storedName(final PropertyNamingStrategy strategy) {
        return attribute == null ? null : strategy.translate(attribute.getName());
    }

    /** The Firestore SDK field for this aggregation under the executing service's naming strategy. */
    AggregateField toAggregateField(final PropertyNamingStrategy strategy) {
        switch (kind) {
            case SUM:
                return AggregateField.sum(storedName(strategy));
            case AVERAGE:
                return AggregateField.average(storedName(strategy));
            default:
                return AggregateField.count();
        }
    }

    /** Reads this aggregation's value from an SDK snapshot of a query run with {@code strategy}. */
    Object read(final AggregateQuerySnapshot snapshot, final PropertyNamingStrategy strategy) {
        final AggregateField field = toAggregateField(strategy);
        switch (kind) {
            case SUM:
                final Object sum = snapshot.get(field);
                return sum == null ? Long.valueOf(0L) : sum;
            case AVERAGE:
                return Optional.ofNullable(snapshot.getDouble(field));
            default:
                return snapshot.getCount();
        }
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Aggregation)) {
            return false;
        }
        final Aggregation<?, ?> other = (Aggregation<?, ?>) o;
        return kind == other.kind
                && (attribute == null ? other.attribute == null
                : other.attribute != null
                && attribute.getDeclaringType().equals(other.attribute.getDeclaringType())
                && attribute.getName().equals(other.attribute.getName()));
    }

    @Override
    public int hashCode() {
        return attribute == null ? kind.hashCode()
                : Objects.hash(kind, attribute.getDeclaringType(), attribute.getName());
    }

    @Override
    public String toString() {
        return kind + (attribute == null ? "" : "(" + attribute.getName() + ")");
    }
}
