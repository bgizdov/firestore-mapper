package io.github.bgizdov.firestore.mapper.provider.firestore;


import com.google.api.core.ApiFuture;
import com.google.cloud.firestore.*;
import com.google.common.collect.Lists;
import io.github.bgizdov.firestore.mapper.PersistenceService;
import io.github.bgizdov.firestore.mapper.exception.OptimisticLockException;
import io.github.bgizdov.firestore.mapper.exception.PersistenceException;
import io.github.bgizdov.firestore.mapper.metadata.*;
import io.github.bgizdov.firestore.mapper.metadata.SetAttribute.Helper;
import io.github.bgizdov.firestore.mapper.provider.firestore.page.PageRequest;
import io.github.bgizdov.firestore.mapper.provider.firestore.query.ProjectionImpl;
import io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder;
import io.github.bgizdov.firestore.mapper.query.Aggregation;
import io.github.bgizdov.firestore.mapper.query.AggregationResult;
import io.github.bgizdov.firestore.mapper.query.Page;
import io.github.bgizdov.firestore.mapper.query.Projection;
import io.github.bgizdov.firestore.mapper.query.Query;
import io.github.bgizdov.firestore.mapper.transaction.Transaction;
import io.github.bgizdov.firestore.mapper.transaction.WriteBatch;
import io.github.bgizdov.firestore.mapper.util.AggregationAccess;
import io.github.bgizdov.firestore.mapper.util.BeanMapper;
import io.github.bgizdov.firestore.mapper.util.ClassMapper;
import io.github.bgizdov.firestore.mapper.util.ClassMapperHelper;
import io.github.bgizdov.firestore.mapper.util.PropertyNamingStrategy;

import java.util.*;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;

class PersistenceServiceImpl implements PersistenceService {

    private final Firestore firestore;
    private final EntityHelper entityHelper;
    private final AttributeValueHelper attributeValueHelper;
    private final PersistenceConfig config;
    private final PropertyNamingStrategy namingStrategy;

    /** A service with its own settings: nothing is shared with other services. */
    PersistenceServiceImpl(final Firestore firestore, final PersistenceConfig config) {
        this.firestore = firestore;
        this.config = config;
        this.namingStrategy = config.getNamingStrategy();
        this.entityHelper = new EntityHelperImpl(config);
        this.attributeValueHelper = new AttributeValueHelper(namingStrategy);
    }

    /** The settings of this service. */
    PersistenceConfig getConfig() {
        return config;
    }

    @Override
    public <T> T create(final T entity) {

        try {
            final CollectionReference collectionReference = getCollectionReference(entity);
            final String id = entityHelper.getId(entity);
            final DocumentReference documentReference = id == null ? collectionReference.document() : collectionReference.document(id);
            final BeanMapper<T> beanMapper = ClassMapper.getBeanMapper(getClass(entity));
            final Map<String, Object> times = EntityWrites.createTimes(beanMapper, new Date());
            EntityWrites.stampInPlace(beanMapper, entity, times);

            final Map<String, Object> data = EntityWrites.forCreate(beanMapper, entity, namingStrategy,
                    id == null ? documentReference.getId() : null, times);
            final WriteResult result = documentReference.create(data).get();
            // after the write succeeded: a class gets the id and version in place, a record is copied with them
            return EntityWrites.created(beanMapper, entity, times, documentReference.getId(),
                    entityHelper.isVersioned(getClass(entity)) ? result.getUpdateTime() : null);
        } catch (InterruptedException | ExecutionException e) {
            throw new PersistenceException(e);
        }
    }

    @SafeVarargs
    @Override
    public final <T> List<WriteResult> set(final T... entities) {
        return set(SetOptions.merge(), entities);
    }

    @SafeVarargs
    @Override
    public final <T> List<WriteResult> setOverwrite(final T... entities) {
        for (T entity : entities) {
            if (entityHelper.isVersioned(getClass(entity))) {
                throw new UnsupportedOperationException("setOverwrite cannot check @Version; use set");
            }
        }
        return set(null, entities);
    }

    private <T> List<WriteResult> set(SetOptions options, final T... entities) {
        final com.google.cloud.firestore.WriteBatch batch = firestore.batch();
        final Map<T, Precondition> preconditions = preconditions(entities);

        for (T entity : entities) {
            final DocumentReference documentReference = getDocumentReference(entity);
            final BeanMapper<T> beanMapper = ClassMapper.getBeanMapper(getClass(entity));
            final Date date = new Date();

            if (preconditions.containsKey(entity)) {
                // Versioned: update every top-level field if the document is unchanged since read
                final Map<String, Object> times = EntityWrites.updateTimes(beanMapper, date);
                EntityWrites.stampInPlace(beanMapper, entity, times);
                VersionSupport.update(batch, documentReference, EntityWrites.forSet(beanMapper, entity, namingStrategy, times),
                        preconditions.get(entity));
            } else if (Objects.isNull(options)) {
                // Overwrite the document: the body is new, so a missing create time is stamped
                final Map<String, Object> times = EntityWrites.overwriteTimes(beanMapper, entity, date);
                EntityWrites.stampInPlace(beanMapper, entity, times);
                batch.set(documentReference, EntityWrites.serialize(beanMapper, entity, namingStrategy, times));
            } else {
                // Merge into the existing document; a null create time is left out, so the stored one stays
                final Map<String, Object> times = EntityWrites.updateTimes(beanMapper, date);
                EntityWrites.stampInPlace(beanMapper, entity, times);
                batch.set(documentReference, EntityWrites.forSet(beanMapper, entity, namingStrategy, times), options);
            }

        }

        return commitVersioned(batch, Arrays.asList(entities), preconditions);
    }

    /**
     * The update-time precondition of each versioned entity, by identity, checked before anything
     * is changed or written.
     */
    private <T> Map<T, Precondition> preconditions(final T[] entities) {
        final Map<T, Precondition> preconditions = new IdentityHashMap<>();
        for (T entity : entities) {
            if (entityHelper.isVersioned(getClass(entity))) {
                preconditions.put(entity, VersionSupport.precondition(entity, entityHelper.getDocumentPath(entity)));
            }
        }
        return preconditions;
    }

    /**
     * Commits the batch. A conflict maps to {@link io.github.bgizdov.firestore.mapper.exception.OptimisticLockException}
     * only when the batch held a versioned write; after success each versioned class gets its new version. A record
     * cannot be changed, so it keeps the version it was read with and must be read again before its next write.
     */
    private <T> List<WriteResult> commitVersioned(final com.google.cloud.firestore.WriteBatch batch,
                                                  final List<T> entities, final Map<T, Precondition> preconditions) {
        final List<WriteResult> results;
        try {
            results = batch.commit().get();
        } catch (InterruptedException | ExecutionException e) {
            throw writeException(e, entities, preconditions);
        }
        for (int i = 0; i < entities.size(); i++) {
            if (preconditions.containsKey(entities.get(i)) && !entities.get(i).getClass().isRecord()) {
                entityHelper.setVersion(entities.get(i), results.get(i).getUpdateTime());
            }
        }
        return results;
    }

    /** {@code OptimisticLockException} for a conflict in a commit with versioned writes, else today's wrapping. */
    private <T> PersistenceException writeException(final Exception e, final List<T> entities,
                                                    final Map<T, Precondition> preconditions) {
        if (!preconditions.isEmpty() && VersionSupport.isConflict(e)) {
            final List<String> paths = entities.stream()
                    .filter(preconditions::containsKey)
                    .map(entity -> entityHelper.getDocumentPath(entity))
                    .collect(Collectors.toList());
            return VersionSupport.conflict(paths, e);
        }
        return new PersistenceException(e);
    }

    @Override
    public <T> WriteResult set(final T entity, final Attribute<T, ?> attribute) {
        Attributes.requireFilled(attribute);
        final DocumentReference documentReference = getDocumentReference(entity);
        final BeanMapper<T> beanMapper = ClassMapper.getBeanMapper(getClass(entity));
        // the merge field must match the key beanMapper.serialize writes
        final List<String> fields = Lists.newArrayList(beanMapper.storedName(attribute.getName(), namingStrategy));
        final boolean versioned = entityHelper.isVersioned(getClass(entity));
        if (versioned && !beanMapper.hasProperty(attribute.getName())) {
            throw new IllegalArgumentException(attribute.getName() + " is not a stored property of "
                    + getClass(entity).getSimpleName());
        }
        final Precondition precondition = versioned
                ? VersionSupport.precondition(entity, entityHelper.getDocumentPath(entity)) : null;
        final Map<String, Object> times = EntityWrites.updateTimes(beanMapper, new Date());
        EntityWrites.stampInPlace(beanMapper, entity, times);
        final Map<String, Object> serialized = EntityWrites.serialize(beanMapper, entity, namingStrategy, times);
        if (versioned) {
            // the same single stored field the merge-field write would write
            final Map<String, Object> data = new HashMap<>();
            fields.forEach(field -> data.put(field, serialized.get(field)));
            final com.google.cloud.firestore.WriteBatch batch = firestore.batch();
            VersionSupport.update(batch, documentReference, data, precondition);
            return commitVersioned(batch, List.of(entity), Collections.singletonMap(entity, precondition)).get(0);
        }
        try {
            return documentReference.set(serialized, SetOptions.mergeFields(fields)).get();
        } catch (InterruptedException | ExecutionException e) {
            throw new PersistenceException(e);
        }
    }

    @Override
    public <T> WriteResult set(final SetAttribute<T> setAttribute) {
        try {
            final Class<T> declaringClass = Helper.getDeclaringClass(setAttribute);
            final List<AttributeValue<T, ?>> keyAttributes = SetAttribute.Helper.getKeys(setAttribute);
            final List<AttributeValue<T, ?>> updateValues = SetAttribute.Helper.getAttributeValues(setAttribute);
            final List<ValuePath<?>> valuePaths = SetAttribute.Helper.getValuePaths(setAttribute);

            final Map<String, Object> updateMap = attributeValueHelper.convertToObjectMap(updateValues);
            final List<FieldPath> fieldPaths = attributeValueHelper.getFieldPaths(updateValues);

            attributeValueHelper.addValuePaths(updateMap, valuePaths);
            final List<FieldPath> valueFieldPaths = attributeValueHelper.convertValuePathToFieldPaths(valuePaths);
            fieldPaths.addAll(valueFieldPaths);

            final Optional<String> updateTimeField = entityHelper.getUpdateTimeFieldName(declaringClass);
            updateTimeField.ifPresent(name -> {
                final String storedName = attributeValueHelper.storedName(declaringClass, name);
                updateMap.put(storedName, FieldValue.serverTimestamp());
                fieldPaths.add(FieldPath.of(storedName));
            });

            final String documentPath = entityHelper.getDocumentPath(keyAttributes);
            final DocumentReference documentReference = firestore.document(documentPath);
            return documentReference.set(updateMap, SetOptions.mergeFieldPaths(fieldPaths)).get();

        } catch (final Exception e) {
            throw new PersistenceException(e);
        }
    }

    @Override
    public <T> WriteResult remove(final RemoveAttribute<T> removeAttribute) {
        try {
            final List<AttributeValue<T, ?>> attributeValues = RemoveAttribute.Helper.getAttributeValues(removeAttribute, FieldValue::delete);
            final List<ValuePath<?>> valuePaths = RemoveAttribute.Helper.getValuePaths(removeAttribute);
            final Map<String, Object> valueMap = attributeValueHelper.convertToObjectMap(attributeValues);
            final List<FieldPath> fieldPaths = attributeValueHelper.getFieldPaths(attributeValues);
            attributeValueHelper.addValuePaths(valueMap, valuePaths);
            final List<FieldPath> valueFieldPaths = attributeValueHelper.convertValuePathToFieldPaths(valuePaths);
            fieldPaths.addAll(valueFieldPaths);
            final String documentPath = entityHelper.getDocumentPath(RemoveAttribute.Helper.getKeys(removeAttribute));
            final DocumentReference documentReference = firestore.document(documentPath);
            return documentReference.set(valueMap, SetOptions.mergeFieldPaths(fieldPaths)).get();
        } catch (final Exception e) {
            throw new PersistenceException(e);
        }
    }

    public <T> WriteResult update(final UpdateAttribute<T> updateAttribute) {
        try {
            final Map<String, Object> valueMap = attributeValueHelper.convertToObjectMap(UpdateAttribute.Helper.getAttributeValues(updateAttribute));
            attributeValueHelper.addValuePaths(valueMap, UpdateAttribute.Helper.getValuePaths(updateAttribute));
            final Class<T> declaringClass = UpdateAttribute.Helper.getDeclaringClass(updateAttribute);
            final Optional<String> updateTimeField = entityHelper.getUpdateTimeFieldName(declaringClass);
            updateTimeField.ifPresent(name -> valueMap.put(attributeValueHelper.storedName(declaringClass, name), FieldValue.serverTimestamp()));

            final String documentPath = entityHelper.getDocumentPath(UpdateAttribute.Helper.getKeys(updateAttribute));
            final DocumentReference documentReference = firestore.document(documentPath);
            return documentReference.update(valueMap).get();
        } catch (final Exception e) {
            throw new PersistenceException(e);
        }
    }

    @Override
    public WriteResult updateFields(final String path, final String field, final Object value) {
        try {
            return firestore.document(path).update(field, value).get();
        } catch (InterruptedException | ExecutionException e) {
            throw new PersistenceException(e);
        }
    }

    @Override
    public <T> WriteResult updateFields(final List<AttributeValue<T, ?>> keys, final String field, final Object value) {
        return updateFields(keys, Collections.singletonMap(field, value));
    }

    @Override
    public <T> WriteResult updateFields(final List<AttributeValue<T, ?>> keys, final Map<String, Object> fields) {
        final DocumentReference document;
        try {
            document = firestore.document(entityHelper.getDocumentPath(keys));
        } catch (final Exception e) {
            throw new PersistenceException(e);
        }
        // a name that is not a stored property is the caller's mistake: IllegalArgumentException, not wrapped
        final Map<String, Object> storedFields = attributeValueHelper.storedFields(keys, fields);
        try {
            return document.update(storedFields).get();
        } catch (final Exception e) {
            throw new PersistenceException(e);
        }
    }

    @Override
    public WriteResult updateFields(final String path, final Map<String, Object> fields) {
        try {
            // Apply property naming strategy to convert field names (e.g., reactionsCount -> reactions_count)
            // and serialize nested objects with proper field name translation
            final Map<String, Object> translatedFields = new java.util.HashMap<>();

            for (Map.Entry<String, Object> entry : fields.entrySet()) {
                String translatedKey = namingStrategy.translate(entry.getKey());
                // Serialize the value to handle nested objects (e.g., List<Reaction>)
                // This ensures nested objects also get their field names translated
                Object serializedValue = ClassMapper.serialize(entry.getValue(), namingStrategy);
                translatedFields.put(translatedKey, serializedValue);
            }

            return firestore.document(path).update(translatedFields).get();
        } catch (InterruptedException | ExecutionException e) {
            throw new PersistenceException(e);
        }
    }

    @Override
    @SafeVarargs
    public final <T> List<WriteResult> delete(final T... entities) {

        final com.google.cloud.firestore.WriteBatch batch = firestore.batch();
        final Map<T, Precondition> preconditions = preconditions(entities);

        for (T entity : entities) {
            final DocumentReference documentReference = getDocumentReference(entity);
            if (preconditions.containsKey(entity)) {
                batch.delete(documentReference, preconditions.get(entity));
            } else {
                batch.delete(documentReference);
            }
        }

        try {
            return batch.commit().get();
        } catch (InterruptedException | ExecutionException e) {
            throw writeException(e, Arrays.asList(entities), preconditions);
        }
    }

    @Override
    public <T> List<T> find(final Query<T> query) {
        try {

            final ApiFuture<QuerySnapshot> querySnapshot = QueryAdapter.toFirebaseQuery(firestore, query, config).get();
            final List<QueryDocumentSnapshot> documents = querySnapshot.get().getDocuments();

            return documents
                    .stream()
                    .map(document -> EntityReads.read(entityHelper, query.getResultType(), document, namingStrategy))
                    .collect(Collectors.toList());
        } catch (final Exception e) {
            throw new PersistenceException(e);
        }
    }

    @Override
    public <R> List<R> find(final Projection<R> projection) {
        final ProjectionImpl<?, R> impl = (ProjectionImpl<?, R>) projection;
        try {
            return impl.toFirestoreQuery(firestore, config).get().get().getDocuments().stream()
                    .map(document -> ClassMapperHelper.toObject(impl.getResultType(), document, namingStrategy))
                    .collect(Collectors.toList());
        } catch (final Exception e) {
            throw new PersistenceException(e);
        }
    }

    @Override
    public <T> Page<T> page(final Query<T> query, final int size) {
        return pageRequest(query, size).first();
    }

    @Override
    public <T> Page<T> page(final Query<T> query, final int size, final String pageToken) {
        return pageRequest(query, size).resume(pageToken);
    }

    @Override
    public <R> Page<R> page(final Projection<R> projection, final int size) {
        return pageRequest(projection, size).first();
    }

    @Override
    public <R> Page<R> page(final Projection<R> projection, final int size, final String pageToken) {
        return pageRequest(projection, size).resume(pageToken);
    }

    private <T> PageRequest<T> pageRequest(final Query<T> query, final int size) {
        final QueryBuilder<T> queryBuilder = (QueryBuilder<T>) query;
        return new PageRequest<>(firestore, config, queryBuilder, queryBuilder.getSelectedFields(namingStrategy),
                document -> EntityReads.read(entityHelper, queryBuilder.getResultType(), document, namingStrategy), size);
    }

    private <R> PageRequest<R> pageRequest(final Projection<R> projection, final int size) {
        final ProjectionImpl<?, R> impl = (ProjectionImpl<?, R>) projection;
        return new PageRequest<>(firestore, config, impl.getQuery(), impl.getSelectedFields(namingStrategy),
                document -> ClassMapperHelper.toObject(impl.getResultType(), document, namingStrategy), size);
    }

    @Override
    public <T> Optional<T> findById(final Query<T> query) {
        try {
            final QueryBuilder<T> queryBuilder = (QueryBuilder<T>) query;
            final DocumentReference document = firestore.document(queryBuilder.resolvePath(config));
            final DocumentSnapshot documentSnapshot = document.get().get();
            return Optional.ofNullable(EntityReads.read(entityHelper, queryBuilder.getResultType(), documentSnapshot, namingStrategy));
        } catch (final Exception e) {
            throw new PersistenceException(e);
        }
    }

    @Override
    public <T> Optional<DocumentSnapshot> findSnapshotById(Query<T> query) {
        try {
            final QueryBuilder<T> queryBuilder = (QueryBuilder<T>) query;
            final DocumentReference document = firestore.document(queryBuilder.resolvePath(config));
            final DocumentSnapshot documentSnapshot = document.get().get();
            return Objects.isNull(documentSnapshot.getData()) ? Optional.empty() : Optional.of(documentSnapshot);
        } catch (final Exception e) {
            throw new PersistenceException(e);
        }
    }

    @Override
    public <T> T runTransaction(final Function<Transaction, T> transactionConsumer) {
        // the last attempt, and whether its function returned (so a failure came from the commit)
        final AtomicReference<TransactionImpl> attempt = new AtomicReference<>();
        final AtomicBoolean functionReturned = new AtomicBoolean();
        try {
            return firestore
                    .runTransaction(transaction -> {
                        functionReturned.set(false);
                        final TransactionImpl transactionImpl = new TransactionImpl(firestore, transaction, config);
                        attempt.set(transactionImpl);
                        final T result = transactionConsumer.apply(transactionImpl);
                        functionReturned.set(true);
                        return result;
                    }).get();
        } catch (final Exception e) {
            throw functionReturned.get() ? commitException(e, attempt.get()) : batchFunctionException(e, attempt.get());
        }
    }

    @Override
    public List<WriteResult> writeInBatch(final Consumer<WriteBatch> batchConsumer) {
        final com.google.cloud.firestore.WriteBatch batch = firestore.batch();
        final WriteBatchImpl writeBatch = new WriteBatchImpl(firestore, batch, config);
        try {
            batchConsumer.accept(writeBatch);
        } catch (final Exception e) {
            throw batchFunctionException(e, writeBatch);
        }
        final List<WriteResult> results;
        try {
            results = batch.commit().get();
        } catch (final Exception e) {
            throw commitException(e, writeBatch);
        }
        writeBatch.applyVersions(results);
        return results;
    }

    /**
     * For a failure of the caller's batch or transaction function: an {@code OptimisticLockException},
     * or the exception the batch raised for an entity without a version, as is; else today's wrapping.
     */
    private static RuntimeException batchFunctionException(final Exception e, final WriteBatchImpl writes) {
        final Set<Throwable> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Throwable t = e; t != null && seen.add(t); t = t.getCause()) {
            if (t instanceof OptimisticLockException || (writes != null && writes.isRejection(t))) {
                return (RuntimeException) t;
            }
        }
        return new PersistenceException(e);
    }

    /** For a failed commit: {@code OptimisticLockException} on a conflict of a versioned write, else today's wrapping. */
    private static PersistenceException commitException(final Exception e, final WriteBatchImpl writes) {
        if (writes.hasVersionedWrites() && VersionSupport.isConflict(e)) {
            return VersionSupport.conflict(writes.versionedPaths(), e);
        }
        return new PersistenceException(e);
    }

    @Override
    public <T> long count(Query<T> query) {
        try {
            AggregateQuery aggregateQuery = QueryAdapter.toFirebaseQuery(firestore, query, config).count();
            final ApiFuture<AggregateQuerySnapshot> querySnapshot = aggregateQuery.get();
            return querySnapshot.get().getCount();
        } catch (final Exception e) {
            throw new PersistenceException(e);
        }
    }

    @Override
    @Deprecated
    public <T> Object sum(Query<T> query, String fieldName) {
        try {
            AggregateQuery aggregateQuery = QueryAdapter.toFirebaseQuery(firestore, query, config).aggregate(AggregateField.sum(fieldName));
            final ApiFuture<AggregateQuerySnapshot> querySnapshot = aggregateQuery.get();
            return querySnapshot.get().get(AggregateField.sum(fieldName));
        } catch (final Exception e) {
            throw new PersistenceException(e);
        }
    }

    @Override
    public <T> Number sum(final Query<T> query, final Attribute<T, ? extends Number> attribute) {
        return aggregate(query, Aggregation.<T>sum(attribute)).get(Aggregation.<T>sum(attribute));
    }

    @Override
    public <T> Optional<Double> average(final Query<T> query, final Attribute<T, ? extends Number> attribute) {
        return aggregate(query, Aggregation.<T>average(attribute)).get(Aggregation.<T>average(attribute));
    }

    @Override
    @SafeVarargs
    public final <T> AggregationResult aggregate(final Query<T> query, final Aggregation<T, ?>... aggregations) {
        final Set<Aggregation<?, ?>> distinct = new LinkedHashSet<>(Arrays.asList(aggregations));
        if (distinct.isEmpty() || distinct.size() > 5) {
            throw new IllegalArgumentException(
                    "Between 1 and 5 distinct aggregations are required, got " + distinct.size());
        }
        final AggregationAccess access = AggregationAccess.Holder.get();
        try {
            final AggregateField[] fields = distinct.stream()
                    .map(aggregation -> access.field(aggregation, namingStrategy)).toArray(AggregateField[]::new);
            final AggregateQuery aggregateQuery = QueryAdapter.toFirebaseQuery(firestore, query, config)
                    .aggregate(fields[0], Arrays.copyOfRange(fields, 1, fields.length));
            final AggregateQuerySnapshot snapshot = aggregateQuery.get().get();
            final Map<Aggregation<?, ?>, Object> values = new LinkedHashMap<>();
            for (final Aggregation<?, ?> aggregation : distinct) {
                values.put(aggregation, access.read(aggregation, snapshot, namingStrategy));
            }
            return access.result(values);
        } catch (final Exception e) {
            throw new PersistenceException(e);
        }
    }

    @SuppressWarnings("unchecked")
    private <T> Class<T> getClass(final T entity) {
        return (Class<T>) entity.getClass();
    }

    private <T> DocumentReference getDocumentReference(final T entity) {
        final String documentPath = entityHelper.getDocumentPath(entity);
        return firestore.document(documentPath);
    }

    private <T> CollectionReference getCollectionReference(final T entity) {
        final String documentPath = entityHelper.getCollectionPath(entity);
        return firestore.collection(documentPath);
    }
}
