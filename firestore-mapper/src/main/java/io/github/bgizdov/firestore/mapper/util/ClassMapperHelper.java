package io.github.bgizdov.firestore.mapper.util;

import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.QueryDocumentSnapshot;
import com.google.common.base.Preconditions;

import io.github.bgizdov.firestore.mapper.provider.firestore.EntityHelper;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.Map;

public class ClassMapperHelper {

    private ClassMapperHelper() {
    }

    @Nonnull
    public static <T> T toObject(@Nonnull Class<T> valueType, QueryDocumentSnapshot snapshot) {
        Map<String, Object> data = snapshot.getData();
        T result = NamingStrategyClassMapper.convertToCustomClass(data, valueType, snapshot.getReference());
        Preconditions.checkNotNull(result, "Object in a QueryDocumentSnapshot should be non-null");
        applyVersion(result, snapshot);
        return result;
    }

    @Nullable
    public static <T> T toObject(Class<T> resultType, DocumentSnapshot documentSnapshot) {
        Map<String, Object> data = documentSnapshot.getData();
        if (data == null) {
            return null;
        }
        final T result = NamingStrategyClassMapper.convertToCustomClass(data, resultType, documentSnapshot.getReference());
        applyVersion(result, documentSnapshot);
        return result;
    }

    /** Sets the {@code @Version} property of a versioned entity to the snapshot's update time. */
    private static void applyVersion(final Object result, final DocumentSnapshot snapshot) {
        if (result != null && snapshot.getUpdateTime() != null && VersionField.nameOf(result.getClass()).isPresent()) {
            EntityHelper.INSTANCE.setVersion(result, snapshot.getUpdateTime());
        }
    }
}
