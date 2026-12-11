package io.github.bgizdov.firestore.mapper;

import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.WriteResult;
import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.RemoveAttribute;
import io.github.bgizdov.firestore.mapper.metadata.SetAttribute;
import io.github.bgizdov.firestore.mapper.metadata.UpdateAttribute;
import io.github.bgizdov.firestore.mapper.query.Aggregation;
import io.github.bgizdov.firestore.mapper.query.AggregationResult;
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

    <T> T create(T entity);

    <T> List<WriteResult> set(T... entities);

    <T> WriteResult set(T entity, Attribute<T, ?> attribute);

    <T> WriteResult set(SetAttribute<T> setAttribute);
    <T> List<WriteResult> setOverwrite(T... entities);
    <T> WriteResult remove(RemoveAttribute<T> removeAttribute);

    <T> WriteResult update(final UpdateAttribute<T> updateAttribute);

    WriteResult updateFields(String path, String field, Object value);

    /**
     * Update multiple fields atomically using a custom document path.
     * This is useful for subcollections where the path needs to be constructed manually.
     * Field names will be automatically converted using the PropertyNamingStrategy (e.g., reactionsCount -> reactions_count).
     * @param path Full document path (e.g. "fu_discussion/123/fu_post/456")
     * @param fields Map of field names (in Java camelCase) to values to update
     * @return WriteResult from the update operation
     */
    WriteResult updateFields(String path, Map<String, Object> fields);

    <T> List<WriteResult> delete(T... entities);

    <T> List<T> find(Query<T> queryBuilder);

    /** Runs the projection's query fetching only the selected fields, one record per document. */
    <R> List<R> find(Projection<R> projection);

    <T> Optional<T> findById(Query<T> queryBuilder);

    <T> Optional<DocumentSnapshot> findSnapshotById(Query<T> queryBuilder);

    <T> T runTransaction(Function<Transaction, T> transactionConsumer);

    List<WriteResult> writeInBatch(Consumer<WriteBatch> batchConsumer);

    <T> long count(Query<T> query);

    /**
     * Sums a field by its stored name. See {@link #sum(Query, Attribute)} for the typed variant.
     */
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

    static void init() {
    }
}
