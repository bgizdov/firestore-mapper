package io.github.bgizdov.firestore.mapper.util;

import com.google.cloud.firestore.AggregateField;
import com.google.cloud.firestore.AggregateQuerySnapshot;
import io.github.bgizdov.firestore.mapper.query.Aggregation;
import io.github.bgizdov.firestore.mapper.query.AggregationResult;

import java.util.Map;

/**
 * Internal bridge to the non-public parts of {@link Aggregation} and {@link AggregationResult}.
 * Not part of the supported API.
 */
public interface AggregationAccess {

    /** The Firestore SDK field for the aggregation under the executing service's naming strategy. */
    AggregateField field(Aggregation<?, ?> aggregation, PropertyNamingStrategy strategy);

    /** Reads the aggregation's value from an SDK snapshot of a query run with {@code strategy}. */
    Object read(Aggregation<?, ?> aggregation, AggregateQuerySnapshot snapshot, PropertyNamingStrategy strategy);

    /** Builds a result from the values of the requested aggregations. */
    AggregationResult result(Map<Aggregation<?, ?>, Object> values);

    /** Holder of the installed bridge. */
    final class Holder {
        private static volatile AggregationAccess access;

        private Holder() {
        }

        /** Called once by {@link Aggregation}'s static initializer. */
        public static void install(final AggregationAccess impl) {
            access = impl;
        }

        /** The bridge; forces {@link Aggregation} to initialise so it is always installed. */
        public static AggregationAccess get() {
            if (access == null) {
                try {
                    Class.forName(Aggregation.class.getName(), true, Aggregation.class.getClassLoader());
                } catch (final ClassNotFoundException e) {
                    throw new IllegalStateException(e);
                }
            }
            return access;
        }
    }
}
