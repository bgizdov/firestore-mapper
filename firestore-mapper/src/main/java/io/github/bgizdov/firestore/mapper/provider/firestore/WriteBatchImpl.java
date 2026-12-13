package io.github.bgizdov.firestore.mapper.provider.firestore;

import com.google.cloud.firestore.CollectionReference;
import com.google.cloud.firestore.DocumentReference;
import com.google.cloud.firestore.FieldPath;
import com.google.cloud.firestore.FieldValue;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.Precondition;
import com.google.cloud.firestore.SetOptions;
import com.google.cloud.firestore.UpdateBuilder;
import com.google.cloud.firestore.WriteResult;
import io.github.bgizdov.firestore.mapper.metadata.AttributeValue;
import io.github.bgizdov.firestore.mapper.metadata.RemoveAttribute;
import io.github.bgizdov.firestore.mapper.metadata.SetAttribute;
import io.github.bgizdov.firestore.mapper.metadata.SetAttribute.Helper;
import io.github.bgizdov.firestore.mapper.metadata.UpdateAttribute;
import io.github.bgizdov.firestore.mapper.metadata.ValuePath;
import io.github.bgizdov.firestore.mapper.transaction.WriteBatch;
import io.github.bgizdov.firestore.mapper.util.BeanMapper;
import io.github.bgizdov.firestore.mapper.util.ClassMapper;
import io.github.bgizdov.firestore.mapper.util.PropertyNamingStrategy;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class WriteBatchImpl implements WriteBatch {

    private final Firestore firestore;
    private final UpdateBuilder updateBuilder;
    private final EntityHelper entityHelper;
    private final AttributeValueHelper attributeValueHelper;
    private final PropertyNamingStrategy namingStrategy;
    /** Index of the next write in the commit's results. */
    private int writeCount;
    /** Versioned classes created or set, by write index: their version is refreshed after commit. */
    private final Map<Integer, Object> versionedByWrite = new HashMap<>();
    /** Document paths of the writes made under an update-time precondition. */
    private final List<String> versionedPaths = new ArrayList<>();
    /** The exception this batch raised for an entity it could not write with its version, if any. */
    private RuntimeException rejection;

    /** A batch that writes with the settings of the service that opened it. */
    WriteBatchImpl(final Firestore firestore, final UpdateBuilder updateBuilder, final PersistenceConfig config) {
        this.firestore = firestore;
        this.updateBuilder = updateBuilder;
        this.entityHelper = new EntityHelperImpl(config);
        this.namingStrategy = config.getNamingStrategy();
        this.attributeValueHelper = new AttributeValueHelper(namingStrategy);
    }

    @Override
    public <T> T create(final T entity) {
        final CollectionReference collectionReference = getCollectionReference(entity);
        final String id = entityHelper.getId(entity);
        final BeanMapper<T> beanMapper = ClassMapper.getBeanMapper(getBeanClass(entity));
        final Map<String, Object> times = EntityWrites.createTimes(beanMapper, new Date());
        EntityWrites.stampInPlace(beanMapper, entity, times);
        final DocumentReference document = id == null ? collectionReference.document() : collectionReference.document(id);

        updateBuilder.create(document, EntityWrites.forCreate(beanMapper, entity, namingStrategy,
                id == null ? document.getId() : null, times));
        // the id is needed inside the batch function (it names the document), so it is given when the write is queued;
        // the version only exists after the commit, so a record, which cannot be changed then, gets none
        final T created = EntityWrites.created(beanMapper, entity, times, document.getId(), null);
        if (isVersioned(entity) && !beanMapper.isRecord()) {
            versionedByWrite.put(writeCount, created);
        }
        writeCount++;

        return created;
    }

    @Override
    public <T> void set(final T entity) {
        write(entity, false);
    }

    @Override
    public <T> void setOverwrite(final T entity) {
        write(entity, true);
    }

    private <T> void write(final T entity, final boolean overwrite) {
        final DocumentReference document = getDocumentReference(entity);
        final BeanMapper<T> beanMapper = ClassMapper.getBeanMapper(getBeanClass(entity));
        if (overwrite && isVersioned(entity)) {
            throw reject(new UnsupportedOperationException("setOverwrite cannot check @Version; use set"));
        }
        if (isVersioned(entity)) {
            final String path = entityHelper.getDocumentPath(entity);
            final Precondition precondition = precondition(entity, path);
            final Map<String, Object> times = EntityWrites.updateTimes(beanMapper, new Date());
            EntityWrites.stampInPlace(beanMapper, entity, times);
            try {
                VersionSupport.update(updateBuilder, document, EntityWrites.forSet(beanMapper, entity, namingStrategy, times),
                        precondition);
            } catch (final IllegalStateException e) {
                throw reject(e);
            }
            if (!beanMapper.isRecord()) {
                // a record cannot get its new version: it is read again before its next write
                versionedByWrite.put(writeCount, entity);
            }
            versionedPaths.add(path);
        } else if (overwrite) {
            // replaces the document: the body is new, so a missing create time is stamped
            final Map<String, Object> times = EntityWrites.overwriteTimes(beanMapper, entity, new Date());
            EntityWrites.stampInPlace(beanMapper, entity, times);
            updateBuilder.set(document, EntityWrites.serialize(beanMapper, entity, namingStrategy, times));
        } else {
            // merges into the document; a null create time is left out, so the stored one stays
            final Map<String, Object> times = EntityWrites.updateTimes(beanMapper, new Date());
            EntityWrites.stampInPlace(beanMapper, entity, times);
            updateBuilder.set(document, EntityWrites.forSet(beanMapper, entity, namingStrategy, times), SetOptions.merge());
        }
        writeCount++;
    }

    @Override
    public <T> void set(final SetAttribute<T> setAttribute) {
        final Class<T> declaringClass = Helper.getDeclaringClass(setAttribute);
        final List<AttributeValue<T, ?>> keyAttributes = SetAttribute.Helper.getKeys(setAttribute);
        final List<AttributeValue<T, ?>> attributeValues = SetAttribute.Helper.getAttributeValues(setAttribute);
        final List<ValuePath<?>> valuePaths = SetAttribute.Helper.getValuePaths(setAttribute);

        final Map<String, Object> valueMap = attributeValueHelper.convertToObjectMap(attributeValues);
        final List<FieldPath> fieldPaths = attributeValueHelper.getFieldPaths(attributeValues);

        attributeValueHelper.addValuePaths(valueMap, valuePaths);
        final List<FieldPath> valueFieldPaths = attributeValueHelper.convertValuePathToFieldPaths(valuePaths);
        fieldPaths.addAll(valueFieldPaths);

        final Optional<String> updateTimeField = entityHelper.getUpdateTimeFieldName(declaringClass);
        updateTimeField.ifPresent(name -> {
            final String storedName = attributeValueHelper.storedName(declaringClass, name);
            valueMap.put(storedName, new Date());
            fieldPaths.add(FieldPath.of(storedName));
        });

        final DocumentReference documentReference = firestore.document(entityHelper.getDocumentPath(keyAttributes));
        updateBuilder.set(documentReference, valueMap, SetOptions.mergeFieldPaths(fieldPaths));
        writeCount++;
    }

    @Override
    public <T> void remove(final RemoveAttribute<T> removeAttribute) {
        final List<AttributeValue<T, ?>> attributeValues = RemoveAttribute.Helper.getAttributeValues(removeAttribute, FieldValue::delete);
        final List<ValuePath<?>> valuePaths = RemoveAttribute.Helper.getValuePaths(removeAttribute);
        final Map<String, Object> valueMap = attributeValueHelper.convertToObjectMap(attributeValues);
        final List<FieldPath> fieldPaths = attributeValueHelper.getFieldPaths(attributeValues);
        attributeValueHelper.addValuePaths(valueMap, valuePaths);
        final List<FieldPath> valueFieldPaths = attributeValueHelper.convertValuePathToFieldPaths(valuePaths);
        fieldPaths.addAll(valueFieldPaths);
        final String documentPath = entityHelper.getDocumentPath(RemoveAttribute.Helper.getKeys(removeAttribute));
        final DocumentReference documentReference = firestore.document(documentPath);
        updateBuilder.set(documentReference, valueMap, SetOptions.mergeFieldPaths(fieldPaths));
        writeCount++;
    }

    @Override
    public <T> void update(final UpdateAttribute<T> updateAttribute) {
        final List<AttributeValue<T, ?>> attributeValues = UpdateAttribute.Helper.getAttributeValues(updateAttribute);
        final Map<String, Object> valueMap = attributeValueHelper.convertToObjectMap(attributeValues);
        attributeValueHelper.addValuePaths(valueMap, UpdateAttribute.Helper.getValuePaths(updateAttribute));
        final Class<T> declaringClass = UpdateAttribute.Helper.getDeclaringClass(updateAttribute);
        final Optional<String> updateTimeField = entityHelper.getUpdateTimeFieldName(declaringClass);
        updateTimeField.ifPresent(name -> {
            valueMap.put(attributeValueHelper.storedName(declaringClass, name), new Date());
        });

        final String documentPath = entityHelper.getDocumentPath(UpdateAttribute.Helper.getKeys(updateAttribute));
        final DocumentReference documentReference = firestore.document(documentPath);
        updateBuilder.update(documentReference, valueMap);
        writeCount++;
    }

    @Override
    public void update(final String path, final String field, final Object value) {
        final DocumentReference document = firestore.document(path);
        updateBuilder.update(document, field, value);
        writeCount++;
    }

    @Override
    public <T> void update(final List<AttributeValue<T, ?>> keys, final String field, final Object value) {
        final DocumentReference document = firestore.document(entityHelper.getDocumentPath(keys));
        updateBuilder.update(document, attributeValueHelper.storedFields(keys, Collections.singletonMap(field, value)));
        writeCount++;
    }

    @Override
    public <T> void delete(final T entity) {
        final DocumentReference document = getDocumentReference(entity);
        if (isVersioned(entity)) {
            final String path = entityHelper.getDocumentPath(entity);
            updateBuilder.delete(document, precondition(entity, path));
            versionedPaths.add(path);
        } else {
            updateBuilder.delete(document);
        }
        writeCount++;
    }

    /** Whether a write was made under an update-time precondition, so a failed commit may be a conflict. */
    boolean hasVersionedWrites() {
        return !versionedPaths.isEmpty();
    }

    /** The document paths of the writes made under an update-time precondition. */
    List<String> versionedPaths() {
        return versionedPaths;
    }

    /** Whether {@code t} is the exception this batch raised for an entity it could not write with its version. */
    boolean isRejection(final Throwable t) {
        return t != null && t == rejection;
    }

    /** Sets the version of each versioned class created or set from the commit's write results; records get none. */
    void applyVersions(final List<WriteResult> results) {
        versionedByWrite.forEach((index, entity) -> entityHelper.setVersion(entity, results.get(index).getUpdateTime()));
    }

    private boolean isVersioned(final Object entity) {
        return entityHelper.isVersioned(entity.getClass());
    }

    private Precondition precondition(final Object entity, final String path) {
        try {
            return VersionSupport.precondition(entity, path);
        } catch (final IllegalStateException e) {
            throw reject(e);
        }
    }

    private RuntimeException reject(final RuntimeException e) {
        rejection = e;
        return e;
    }

    @SuppressWarnings("unchecked")
    private <T> Class<T> getBeanClass(final T entity) {
        return (Class<T>) entity.getClass();
    }

    private <T> CollectionReference getCollectionReference(final T entity) {
        return firestore.collection(entityHelper.getCollectionPath(entity));
    }

    private <T> DocumentReference getDocumentReference(final T entity) {
        return firestore.document(entityHelper.getDocumentPath(entity));
    }
}
