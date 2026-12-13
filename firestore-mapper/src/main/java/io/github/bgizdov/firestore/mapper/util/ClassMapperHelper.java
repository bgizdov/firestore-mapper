package io.github.bgizdov.firestore.mapper.util;

import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.QueryDocumentSnapshot;
import com.google.common.base.Preconditions;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.Map;

public class ClassMapperHelper {

    private ClassMapperHelper() {
    }

    /** Reads a query result into {@code valueType}, matching stored names with {@code namingStrategy}. */
    @Nonnull
    public static <T> T toObject(@Nonnull Class<T> valueType, QueryDocumentSnapshot snapshot,
                                 PropertyNamingStrategy namingStrategy) {
        Map<String, Object> data = snapshot.getData();
        T result = NamingStrategyClassMapper.convertToCustomClass(data, valueType, snapshot.getReference(), namingStrategy);
        Preconditions.checkNotNull(result, "Object in a QueryDocumentSnapshot should be non-null");
        applyVersion(result, snapshot);
        return result;
    }

    /** Reads a document into {@code resultType}, matching stored names with {@code namingStrategy}; null when missing. */
    @Nullable
    public static <T> T toObject(Class<T> resultType, DocumentSnapshot documentSnapshot,
                                 PropertyNamingStrategy namingStrategy) {
        Map<String, Object> data = documentSnapshot.getData();
        if (data == null) {
            return null;
        }
        final T result = NamingStrategyClassMapper.convertToCustomClass(data, resultType, documentSnapshot.getReference(),
                namingStrategy);
        applyVersion(result, documentSnapshot);
        return result;
    }

    /** Sets the {@code @Version} property of a versioned entity to the snapshot's update time. */
    @SuppressWarnings("unchecked")
    private static <T> void applyVersion(final T result, final DocumentSnapshot snapshot) {
        if (result != null && snapshot.getUpdateTime() != null && VersionField.nameOf(result.getClass()).isPresent()) {
            ClassMapper.getBeanMapper((Class<T>) result.getClass()).setVersion(result, snapshot.getUpdateTime());
        }
    }
}
