package io.github.bgizdov.firestore.mapper.provider.firestore.query;

import com.google.common.collect.Lists;
import io.github.bgizdov.firestore.mapper.entity.EntityParentCache;
import io.github.bgizdov.firestore.mapper.entity.EntityParentCache.FieldCollectionMapping;
import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.AttributeValue;
import io.github.bgizdov.firestore.mapper.provider.firestore.AttributeValueHelper;
import io.github.bgizdov.firestore.mapper.provider.firestore.EntityHelper;
import lombok.Getter;

import java.util.List;
import java.util.Objects;

public final class QueryBuilder<T> extends QueryImpl<T> {
    @Getter private final String path;
    // the path writes put in front of a sub-collection whose parent is named by class
    // (@Parent(X.class)): every segment that came from a class is unprefixed
    private final String unprefixedPath;
    @Getter private Class<T> resultType;
    @Getter private boolean collectionGroup;
    private final AttributeValueHelper attributeValueHelper;

    private QueryBuilder(final String path, final String unprefixedPath, final Class<T> resultType,
                         final boolean collectionGroup) {
        this.path = path;
        this.unprefixedPath = unprefixedPath;
        this.resultType = resultType;
        this.attributeValueHelper = new AttributeValueHelper();
        this.collectionGroup = collectionGroup;
    }

    public static <S> QueryBuilder<S> collection(final Class<S> type) {
        return new QueryBuilder<>(getCollectionName(type), getUnprefixedName(type), type, false);
    }

    public static <S> QueryBuilder<S> collection(final String path, final Class<S> resultType) {
        return new QueryBuilder<>(path, path, resultType, false);
    }

    public static <S> QueryBuilder<S> collectionGroup(final Class<S> type) {
        return new QueryBuilder<>(getCollectionName(type), getUnprefixedName(type), type, true);
    }

    public static <S> QueryBuilder<S> collectionGroup(final String path, final Class<S> resultType) {
        return new QueryBuilder<>(path, path, resultType, true);
    }

    public <S> QueryBuilder<S> subCollection(final Class<S> type) {
        // writes drop the prefix only from a parent named by class; a literal parent collection,
        // or no parent at all, keeps the queried path as given (as in 2.0.0)
        final String parentPart = hasClassParent(type, resultType) ? unprefixedPath : path;
        return new QueryBuilder<>(parentPart + "/" + getCollectionName(type),
            parentPart + "/" + getUnprefixedName(type), type, collectionGroup);
    }

    public <S> QueryBuilder<S> subCollection(final String collection, final Class<S> resultClass) {
        return new QueryBuilder<>(path + "/" + collection, unprefixedPath + "/" + collection, resultClass,
            collectionGroup);
    }

    public QueryBuilder<T> withId(final String id) {
        return new QueryBuilder<>(path + "/" + id, unprefixedPath + "/" + id, resultType, collectionGroup);
    }

    public QueryBuilder<T> withPath(final String pathValue) {
        return new QueryBuilder<>(path + pathValue, unprefixedPath + pathValue, resultType, collectionGroup);
    }

    @SuppressWarnings("unchecked")
    public static <T, V> QueryBuilder<T> withKey(Attribute<T, V> attribute, V value) {
        return withKeys(Lists.newArrayList(AttributeValue.of(attribute, value)));
    }

    public static <T> QueryBuilder<T> withKeys(List<AttributeValue<T, ?>> attributeValues) {
        if (Objects.isNull(attributeValues) || attributeValues.size() == 0 ) {
            throw new IllegalArgumentException("key Attriutes are required");
        }
        final AttributeValueHelper attributeValueHelper = new AttributeValueHelper();
        final T entity = attributeValueHelper.createEntity(attributeValues);
        final String documentPath = EntityHelper.INSTANCE.getDocumentPath(entity);

        final Class<T> type = attributeValues.get(0).getAttribute().getDeclaringType();
        return new QueryBuilder<>(documentPath, unprefixLastCollection(documentPath, type), type, false);
    }

    public <S> QueryBuilder<S> resultType(final Class<S> resultClass) {
        return new QueryBuilder<>(path, unprefixedPath, resultClass, collectionGroup);
    }

    // true when type's own parent (the last segment writes put in front of it) is the class parent
    private static boolean hasClassParent(final Class<?> type, final Class<?> parent) {
        final List<FieldCollectionMapping> mappings = EntityParentCache.INSTANCE.getFieldCollectionMappings(type);
        return !mappings.isEmpty() && mappings.get(mappings.size() - 1).getMappedClass() == parent;
    }

    private static String getCollectionName(final Class<?> type) {
        return EntityHelper.INSTANCE.getMappedCollection(type);
    }

    private static String getUnprefixedName(final Class<?> type) {
        return EntityHelper.getEntity(type).value();
    }

    // documentPath ends with ".../<prefixed collection>/<id>"; the collection segment is swapped
    // for the unprefixed name
    private static String unprefixLastCollection(final String documentPath, final Class<?> type) {
        final int idStart = documentPath.lastIndexOf('/');
        final String collectionPart = documentPath.substring(0, idStart);
        final String mapped = getCollectionName(type);
        if (!collectionPart.endsWith(mapped)) {
            return documentPath;
        }
        return collectionPart.substring(0, collectionPart.length() - mapped.length())
            + getUnprefixedName(type) + documentPath.substring(idStart);
    }
}
