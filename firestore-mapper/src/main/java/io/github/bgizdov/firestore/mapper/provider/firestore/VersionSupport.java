package io.github.bgizdov.firestore.mapper.provider.firestore;

import com.google.api.gax.rpc.ApiException;
import com.google.api.gax.rpc.StatusCode;
import com.google.cloud.firestore.DocumentReference;
import com.google.cloud.firestore.FieldPath;
import com.google.cloud.firestore.Precondition;
import com.google.cloud.firestore.UpdateBuilder;
import com.google.cloud.Timestamp;
import io.github.bgizdov.firestore.mapper.exception.OptimisticLockException;
import io.github.bgizdov.firestore.mapper.util.ClassMapper;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Helpers for writes of entities with a {@code @Version} field (optimistic locking). */
final class VersionSupport {

    private VersionSupport() {
    }

    /**
     * The precondition that the document still has the update time the entity was read with.
     *
     * @throws IllegalStateException if the entity has no version
     */
    static Precondition precondition(final Object entity, final String documentPath) {
        return Precondition.updatedAt(version(entity)
                .orElseThrow(() -> new IllegalStateException(entity.getClass().getSimpleName() + " "
                        + documentPath + " has no version: read it first, or use create")));
    }

    @SuppressWarnings("unchecked")
    private static <T> Optional<Timestamp> version(final T entity) {
        return ClassMapper.getBeanMapper((Class<T>) entity.getClass()).getVersionValue(entity);
    }

    /**
     * Whether the cause chain holds an RPC error that a failed update-time precondition gives:
     * {@code FAILED_PRECONDITION} (changed) or {@code NOT_FOUND} (deleted).
     */
    static boolean isConflict(final Throwable t) {
        final Set<Throwable> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Throwable current = t; current != null && seen.add(current); current = current.getCause()) {
            if (current instanceof ApiException) {
                final StatusCode.Code code = ((ApiException) current).getStatusCode().getCode();
                if (code == StatusCode.Code.FAILED_PRECONDITION || code == StatusCode.Code.NOT_FOUND) {
                    return true;
                }
            }
        }
        return false;
    }

    static OptimisticLockException conflict(final List<String> documentPaths, final Throwable cause) {
        return new OptimisticLockException(
                "Document(s) " + String.join(", ", documentPaths) + " changed or deleted since read", cause);
    }

    /**
     * Adds an update of every top-level key of {@code data} under {@code precondition}. Each key is
     * one {@link FieldPath} segment, so keys are never split on dots; null values are written as nulls.
     *
     * @throws IllegalStateException if {@code data} is empty
     */
    static void update(final UpdateBuilder<?> builder, final DocumentReference ref,
                       final Map<String, Object> data, final Precondition precondition) {
        if (data.isEmpty()) {
            throw new IllegalStateException("Versioned update of " + ref.getPath() + " has no stored field to write");
        }
        final Iterator<Map.Entry<String, Object>> entries = data.entrySet().iterator();
        final Map.Entry<String, Object> first = entries.next();
        final Object[] more = new Object[(data.size() - 1) * 2];
        for (int i = 0; entries.hasNext(); i += 2) {
            final Map.Entry<String, Object> entry = entries.next();
            more[i] = FieldPath.of(entry.getKey());
            more[i + 1] = entry.getValue();
        }
        builder.update(ref, precondition, FieldPath.of(first.getKey()), first.getValue(), more);
    }
}
