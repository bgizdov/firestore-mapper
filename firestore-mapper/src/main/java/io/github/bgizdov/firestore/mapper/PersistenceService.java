package io.github.bgizdov.firestore.mapper;

import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.WriteResult;
import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.AttributeValue;
import io.github.bgizdov.firestore.mapper.metadata.RemoveAttribute;
import io.github.bgizdov.firestore.mapper.metadata.SetAttribute;
import io.github.bgizdov.firestore.mapper.metadata.UpdateAttribute;
import io.github.bgizdov.firestore.mapper.query.Aggregation;
import io.github.bgizdov.firestore.mapper.query.AggregationResult;
import io.github.bgizdov.firestore.mapper.query.Page;
import io.github.bgizdov.firestore.mapper.query.Projection;
import io.github.bgizdov.firestore.mapper.query.Query;
import io.github.bgizdov.firestore.mapper.transaction.Transaction;
import io.github.bgizdov.firestore.mapper.transaction.WriteBatch;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;

@SuppressWarnings("unchecked")
public interface PersistenceService {

    /**
     * Creates the document; it fails if one exists. Both times get the same value, a missing id is generated and
     * stored in the {@code @Id} field, and a versioned entity gets the new version. Returns the entity with them: the
     * same instance for a class, a new instance for a record (the record passed in is not changed).
     */
    <T> T create(T entity);

    /**
     * Merges each entity into its document. The update time is stamped and a null {@code @CreateTime} is left out. A
     * class gets the update time, and a versioned class its new version, in place; a record is not changed, so a
     * versioned record must be read again before its next write.
     */
    <T> List<WriteResult> set(T... entities);

    /**
     * Writes one stored field of the entity. The update time is stamped like {@link #set(Object[])} does: in place for
     * a class and in the written map for a record, but only the one attribute is written, so the update time reaches the
     * document only when the attribute is the update time itself.
     */
    <T> WriteResult set(T entity, Attribute<T, ?> attribute);

    <T> WriteResult set(SetAttribute<T> setAttribute);
    <T> List<WriteResult> setOverwrite(T... entities);
    <T> WriteResult remove(RemoveAttribute<T> removeAttribute);

    <T> WriteResult update(final UpdateAttribute<T> updateAttribute);

    WriteResult updateFields(String path, String field, Object value);

    /**
     * Update multiple fields atomically using a custom document path. The path is used literally: no
     * collection prefix is added. To have the prefix applied, use {@link #updateFields(List, Map)}.
     * This is useful for subcollections where the path needs to be constructed manually.
     * Field names are converted with the naming strategy of this service (e.g., reactionsCount -> reactions_count).
     * @param path Full document path (e.g. "fu_discussion/123/fu_post/456")
     * @param fields Map of field names (in Java camelCase) to values to update
     * @return WriteResult from the update operation
     */
    WriteResult updateFields(String path, Map<String, Object> fields);

    /**
     * Updates one field of the document named by its keys, building the path like {@code update(UpdateAttribute)}: the
     * collection prefix and the parent layout apply, so a prefixed child is found under its prefixed
     * parent. The field is a Java property name of {@code T}; it is translated with this service's naming strategy.
     * Neither timestamp is written.
     * Each name must be a stored property of {@code T}: the {@code @Version} property, a {@code @Transient}
     * one, a name that is not a property and a dotted path are rejected with an {@code IllegalArgumentException}.
     *
     * @param keys the {@code @Id} and every {@code @Parent} / {@code @IdReference} value of the entity
     * @return WriteResult from the update operation
     */
    <T> WriteResult updateFields(List<AttributeValue<T, ?>> keys, String field, Object value);

    /**
     * Updates several fields of the document named by its keys in one call. Same path and name rules as
     * {@link #updateFields(List, String, Object)}; the map keys are Java property names of {@code T}.
     */
    <T> WriteResult updateFields(List<AttributeValue<T, ?>> keys, Map<String, Object> fields);

    <T> List<WriteResult> delete(T... entities);

    <T> List<T> find(Query<T> queryBuilder);

    /** Runs the projection's query fetching only the selected fields, one record per document. */
    <R> List<R> find(Projection<R> projection);

    /**
     * The first page of a query. The query needs at least one explicit {@code orderBy} (an inequality filter's
     * implied ordering does not count) and no limit, offset or cursor; the document id is added as the final
     * tie-breaker. A {@code select} still applies, with the ordering fields fetched as well.
     *
     * @throws IllegalArgumentException if size is below 1 or the query cannot be paged
     */
    <T> Page<T> page(Query<T> query, int size);

    /**
     * The page a token from an earlier page of the same query starts. The token is readable and editable
     * by clients, but cannot widen the query's results.
     *
     * @throws IllegalArgumentException if the token is null, blank, does not decode or holds another ordering,
     *     or as {@link #page(Query, int)}
     */
    <T> Page<T> page(Query<T> query, int size, String pageToken);

    /** The first page of a projection; see {@link #page(Query, int)}. */
    <R> Page<R> page(Projection<R> projection, int size);

    /** The page of a projection a token starts; see {@link #page(Query, int, String)}. */
    <R> Page<R> page(Projection<R> projection, int size, String pageToken);

    <T> Optional<T> findById(Query<T> queryBuilder);

    <T> Optional<DocumentSnapshot> findSnapshotById(Query<T> queryBuilder);

    <T> T runTransaction(Function<Transaction, T> transactionConsumer);

    List<WriteResult> writeInBatch(Consumer<WriteBatch> batchConsumer);

    <T> long count(Query<T> query);

    /**
     * Sums a field by its stored name.
     *
     * @deprecated the field name is used as it is, so it ignores the naming strategy and returns an untyped
     *             {@code Object}; use {@link #sum(Query, Attribute)}
     */
    @Deprecated
    <T> Object sum(Query<T> query, String field);

    /** Sum of a numeric attribute: a Long for integers, a Double otherwise, 0L when nothing matches. */
    <T> Number sum(Query<T> query, Attribute<T, ? extends Number> attribute);

    /** Average of a numeric attribute, empty when nothing matches. */
    <T> Optional<Double> average(Query<T> query, Attribute<T, ? extends Number> attribute);

    /**
     * Runs 1 to 5 distinct aggregations in one request; duplicates are collapsed.
     *
     * @throws IllegalArgumentException if fewer than 1 or more than 5 distinct aggregations are given
     */
    @SuppressWarnings("unchecked")
    <T> AggregationResult aggregate(Query<T> query, Aggregation<T, ?>... aggregations);
}
