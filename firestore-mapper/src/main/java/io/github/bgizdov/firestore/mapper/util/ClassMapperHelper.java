package io.github.bgizdov.firestore.mapper.util;

import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.QueryDocumentSnapshot;
import com.google.common.base.Preconditions;
import io.github.bgizdov.firestore.mapper.entity.Entity;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;

public class ClassMapperHelper {

    private ClassMapperHelper() {
    }

    /** Reads a query result into {@code valueType}, matching stored names with {@code namingStrategy}. */
    @Nonnull
    public static <T> T toObject(@Nonnull Class<T> valueType, QueryDocumentSnapshot snapshot,
                                 PropertyNamingStrategy namingStrategy) {
        T result = toObject(valueType, (DocumentSnapshot) snapshot, namingStrategy);
        Preconditions.checkNotNull(result, "Object in a QueryDocumentSnapshot should be non-null");
        return result;
    }

    /**
     * Reads a document into {@code resultType}, matching stored names with {@code namingStrategy}; null when missing.
     * A versioned class gets its {@code @Version} set to the update time. An {@code @Entity} record cannot be changed
     * after it is built, so it gets the document id in its {@code @Id} component and the update time in its
     * {@code @Version} component when it is constructed; stored values of those two are not read.
     */
    @Nullable
    public static <T> T toObject(Class<T> resultType, DocumentSnapshot documentSnapshot,
                                 PropertyNamingStrategy namingStrategy) {
        Map<String, Object> data = documentSnapshot.getData();
        if (data == null) {
            return null;
        }
        if (resultType.isRecord() && resultType.isAnnotationPresent(Entity.class)) {
            return toEntityRecord(resultType, data, documentSnapshot, namingStrategy);
        }
        final T result = NamingStrategyClassMapper.convertToCustomClass(data, resultType, documentSnapshot.getReference(),
                namingStrategy);
        applyVersion(result, documentSnapshot);
        return result;
    }

    private static <T> T toEntityRecord(final Class<T> type, final Map<String, Object> data,
                                        final DocumentSnapshot snapshot, final PropertyNamingStrategy namingStrategy) {
        final BeanMapper<T> mapper = ClassMapper.getBeanMapper(type);
        final Map<String, Object> values = new HashMap<>();
        mapper.getId().ifPresent(id -> values.put(id, snapshot.getId()));
        mapper.getVersion().ifPresent(version -> values.put(version,
                snapshot.getUpdateTime() == null ? null : mapper.versionValue(snapshot.getUpdateTime())));
        return RecordMapper.deserializeEntity(data, type, new NamingStrategyClassMapper.DeserializeContext(
                NamingStrategyClassMapper.ErrorPath.EMPTY, snapshot.getReference(), namingStrategy), values);
    }

    /** Sets the {@code @Version} property of a versioned entity to the snapshot's update time. */
    @SuppressWarnings("unchecked")
    private static <T> void applyVersion(final T result, final DocumentSnapshot snapshot) {
        if (result != null && !result.getClass().isRecord() && snapshot.getUpdateTime() != null
                && VersionField.nameOf(result.getClass()).isPresent()) {
            ClassMapper.getBeanMapper((Class<T>) result.getClass()).setVersion(result, snapshot.getUpdateTime());
        }
    }
}
