package io.github.bgizdov.firestore.mapper.provider.firestore;

import com.google.cloud.Timestamp;
import io.github.bgizdov.firestore.mapper.entity.Entity;
import io.github.bgizdov.firestore.mapper.entity.EntityDeclarationException;
import io.github.bgizdov.firestore.mapper.metadata.AttributeValue;

import io.github.bgizdov.firestore.mapper.util.PropertyNamingStrategy;

import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface EntityHelper {

    <T> String getDocumentPath(T entity);

    <T> String getDocumentPath(List<AttributeValue<T, ?>> attributeValues);

    <T> String getCollectionPath(T entity);

    <T> String getCollectionPath(List<AttributeValue<T, ?>> attributeValues);

    <T> void setId(T entity, String id);

    <T> String getId(T entity);

    <T> void setCreateTime(T entity);

    <T> boolean setCreateTime(T entity, Date date);

    <T> Optional<Date> getCreateTime(T entity);

    Optional<String> getCreateTimeFieldName(Class<?> type);

    <T> boolean setUpdateTime(T entity);

    <T> boolean setUpdateTime(T entity, Date date);

    Optional<String> getUpdateTimeFieldName(Class<?> type);

    boolean isVersioned(Class<?> type);

    <T> Optional<Timestamp> getVersion(T entity);

    <T> void setVersion(T entity, Timestamp version);

    <T> Set<String> getAllRequiredIdFields(Class<T> type);

    <T> void validateIdsNotNull(T object);

    String getMappedCollection(final Class<?> aClass);

    static Entity getEntity(final Class<?> aClass) {
        final Entity annotation = aClass.getAnnotation(Entity.class);
        if (annotation == null) {
            throw new EntityDeclarationException("No annotation found for Entity: " + aClass);
        }
        return annotation;
    }

    public PropertyNamingStrategy getPropertyNamingStrategy();

    public void setPropertyNamingStrategy(PropertyNamingStrategy propertyNamingStrategy);

    EntityHelper INSTANCE = new EntityHelperImpl();

    void setCollectionNamePrefix(String collectionNamePrefix);
}
