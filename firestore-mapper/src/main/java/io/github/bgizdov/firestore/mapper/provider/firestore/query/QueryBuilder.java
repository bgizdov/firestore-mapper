package io.github.bgizdov.firestore.mapper.provider.firestore.query;

import com.google.common.collect.Lists;
import io.github.bgizdov.firestore.mapper.entity.EntityDeclarationException;
import io.github.bgizdov.firestore.mapper.entity.EntityParentCache;
import io.github.bgizdov.firestore.mapper.entity.EntityParentCache.FieldCollectionMapping;
import io.github.bgizdov.firestore.mapper.exception.PersistenceException;
import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.AttributeValue;
import io.github.bgizdov.firestore.mapper.provider.firestore.EntityHelper;
import io.github.bgizdov.firestore.mapper.provider.firestore.EntityHelperImpl;
import io.github.bgizdov.firestore.mapper.provider.firestore.PersistenceConfig;
import io.github.bgizdov.firestore.mapper.util.BeanMapper;
import io.github.bgizdov.firestore.mapper.util.ClassMapper;
import lombok.Getter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * A query, or a document for {@code findById}, built without any settings. The path is kept as
 * segments; the service that runs the query resolves them with its own {@link PersistenceConfig},
 * so one query object can run against services with different collection prefixes.
 */
public final class QueryBuilder<T> extends QueryImpl<T> {
    private final List<Segment> path;
    @Getter private Class<T> resultType;
    @Getter private boolean collectionGroup;

    /** One piece of a path, resolved by the executing service. */
    @FunctionalInterface
    private interface Segment {
        String resolve(PersistenceConfig config);
    }

    private QueryBuilder(final List<Segment> path, final Class<T> resultType, final boolean collectionGroup) {
        this.path = Collections.unmodifiableList(path);
        this.resultType = resultType;
        this.collectionGroup = collectionGroup;
    }

    public static <S> QueryBuilder<S> collection(final Class<S> type) {
        return new QueryBuilder<>(List.of(entityCollection(type)), type, false);
    }

    public static <S> QueryBuilder<S> collection(final String path, final Class<S> resultType) {
        return new QueryBuilder<>(List.of(literal(path)), resultType, false);
    }

    public static <S> QueryBuilder<S> collectionGroup(final Class<S> type) {
        return new QueryBuilder<>(List.of(entityCollection(type)), type, true);
    }

    public static <S> QueryBuilder<S> collectionGroup(final String path, final Class<S> resultType) {
        return new QueryBuilder<>(List.of(literal(path)), resultType, true);
    }

    public <S> QueryBuilder<S> subCollection(final Class<S> type) {
        return new QueryBuilder<>(append(literal("/"), entityCollection(type)), type, collectionGroup);
    }

    public <S> QueryBuilder<S> subCollection(final String collection, final Class<S> resultClass) {
        return new QueryBuilder<>(append(literal("/" + collection)), resultClass, collectionGroup);
    }

    public QueryBuilder<T> withId(final String id) {
        return new QueryBuilder<>(append(literal("/" + id)), resultType, collectionGroup);
    }

    public QueryBuilder<T> withPath(final String pathValue) {
        return new QueryBuilder<>(append(literal(pathValue)), resultType, collectionGroup);
    }

    @SuppressWarnings("unchecked")
    public static <T, V> QueryBuilder<T> withKey(Attribute<T, V> attribute, V value) {
        return withKeys(Lists.newArrayList(AttributeValue.of(attribute, value)));
    }

    /**
     * The document named by its keys: the {@code @Id} and every {@code @Parent} and {@code @IdReference}
     * value. The keys are checked now; the path is built by the service that runs the query, with its prefix.
     *
     * @throws IllegalArgumentException if no keys are given
     * @throws EntityDeclarationException if the entity has no {@code @Id} field
     * @throws PersistenceException if the {@code @Id} or an {@code @IdReference} value is missing
     * @throws NullPointerException if a parent id is missing
     */
    public static <T> QueryBuilder<T> withKeys(List<AttributeValue<T, ?>> attributeValues) {
        if (Objects.isNull(attributeValues) || attributeValues.isEmpty()) {
            throw new IllegalArgumentException("key Attriutes are required");
        }
        final List<AttributeValue<T, ?>> keys = Collections.unmodifiableList(new ArrayList<>(attributeValues));
        final Class<T> type = keys.get(0).getAttribute().getDeclaringType();
        requireKeys(type, keys);
        return new QueryBuilder<>(List.of(config -> new EntityHelperImpl(config).getDocumentPath(keys)), type, false);
    }

    public <S> QueryBuilder<S> resultType(final Class<S> resultClass) {
        return new QueryBuilder<>(path, resultClass, collectionGroup);
    }

    /**
     * The path of the collection or document under {@code config}: collections named by an entity
     * class get its prefix, literal segments are used as given. Internal: services call it to run the query.
     */
    public String resolvePath(final PersistenceConfig config) {
        Objects.requireNonNull(config, "config");
        final StringBuilder resolved = new StringBuilder();
        for (final Segment segment : path) {
            resolved.append(segment.resolve(config));
        }
        return resolved.toString();
    }

    private List<Segment> append(final Segment... segments) {
        final List<Segment> appended = new ArrayList<>(path);
        Collections.addAll(appended, segments);
        return appended;
    }

    private static Segment literal(final String value) {
        return config -> value;
    }

    // the @Entity is checked now; the prefix is the executing service's
    private static Segment entityCollection(final Class<?> type) {
        final String collection = EntityHelper.getEntity(type).value();
        return config -> config.getCollectionPrefix() + collection;
    }

    // the checks the key-list path makes when it is built, made now: an @Id field, then id values, then parent ids
    private static <T> void requireKeys(final Class<T> type, final List<AttributeValue<T, ?>> keys) {
        if (ClassMapper.getBeanMapper(type).getId().isEmpty()) {
            throw new EntityDeclarationException("@Id not found for class: " + type);
        }
        final Map<String, Object> values = new HashMap<>();
        for (final AttributeValue<T, ?> key : keys) {
            final String name = key.getAttribute().getName();
            if (values.containsKey(name)) {
                throw new IllegalArgumentException("Duplicate key attribute: " + name);
            }
            values.put(name, key.getAttributeValue().getValue());
        }
        try {
            for (final String field : requiredIdFields(type)) {
                Objects.requireNonNull(values.get(field), "Id/IdReferences are required: " + field);
            }
        } catch (final RuntimeException e) {
            throw new PersistenceException(e);
        }
        for (final FieldCollectionMapping parent : EntityParentCache.INSTANCE.getFieldCollectionMappings(type)) {
            Objects.requireNonNull(values.get(parent.getField()), "parent id cannot be null: " + parent.getField());
        }
    }

    private static Set<String> requiredIdFields(final Class<?> type) {
        final BeanMapper<?> beanMapper = ClassMapper.getBeanMapper(type);
        final Set<String> fields = new LinkedHashSet<>();
        beanMapper.getId().ifPresent(fields::add);
        fields.addAll(beanMapper.getIdReferences().keySet());
        return fields;
    }
}
