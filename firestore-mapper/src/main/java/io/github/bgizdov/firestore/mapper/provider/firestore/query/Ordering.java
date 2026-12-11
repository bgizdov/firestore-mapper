package io.github.bgizdov.firestore.mapper.provider.firestore.query;

import com.google.cloud.firestore.Query.Direction;

/**
 * One {@code orderBy} call on a query: the stored field path and its direction. Not null-checked, so a bad
 * {@code orderBy} argument still fails when the query is built, as before pages were recorded.
 * Internal: not part of the supported API.
 */
public record Ordering(String fieldPath, Direction direction) {
}
