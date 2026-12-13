package io.github.bgizdov.firestore.mapper.provider.firestore;

import com.google.cloud.firestore.DocumentSnapshot;
import io.github.bgizdov.firestore.mapper.util.ClassMapperHelper;
import io.github.bgizdov.firestore.mapper.util.PropertyNamingStrategy;

/** Reads documents into entities for the service, its batches and its transactions. */
final class EntityReads {

    private EntityReads() {
    }

    /**
     * Reads a document into an entity with its id, taken from the document path, and its version; null when the
     * document is missing. A record gets both through its constructor, a class gets them in place.
     */
    static <T> T read(final EntityHelper entityHelper, final Class<T> type, final DocumentSnapshot snapshot,
                      final PropertyNamingStrategy namingStrategy) {
        final T object = ClassMapperHelper.toObject(type, snapshot, namingStrategy);
        if (object != null && !object.getClass().isRecord()) {
            entityHelper.setId(object, snapshot.getId());
        }
        return object;
    }
}
