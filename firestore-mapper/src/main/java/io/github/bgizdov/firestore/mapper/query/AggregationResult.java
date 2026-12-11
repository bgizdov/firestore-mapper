package io.github.bgizdov.firestore.mapper.query;

import java.util.Map;
import java.util.Objects;

/** The values of the aggregations requested in one {@code PersistenceService.aggregate} call. */
public final class AggregationResult {

    private final Map<Aggregation<?, ?>, Object> values;

    AggregationResult(final Map<Aggregation<?, ?>, Object> values) {
        this.values = Map.copyOf(values);
    }

    /**
     * The value of an aggregation that was requested in the call.
     *
     * @throws IllegalArgumentException if the aggregation was not requested
     */
    @SuppressWarnings("unchecked")
    public <R> R get(final Aggregation<?, R> aggregation) {
        Objects.requireNonNull(aggregation, "aggregation must not be null");
        if (!values.containsKey(aggregation)) {
            throw new IllegalArgumentException("Aggregation was not requested: " + aggregation);
        }
        return (R) values.get(aggregation);
    }
}
