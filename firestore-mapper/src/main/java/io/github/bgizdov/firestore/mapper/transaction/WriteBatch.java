package io.github.bgizdov.firestore.mapper.transaction;

import io.github.bgizdov.firestore.mapper.metadata.AttributeValue;
import io.github.bgizdov.firestore.mapper.metadata.RemoveAttribute;
import io.github.bgizdov.firestore.mapper.metadata.SetAttribute;
import io.github.bgizdov.firestore.mapper.metadata.UpdateAttribute;

import java.util.List;

public interface WriteBatch {

    /**
     * Queues the creation of the document. The id is known at once, so the entity is returned with its id and both
     * times: the same instance for a class, a new instance for a record. A versioned class gets its version after the
     * commit of a batch; a transaction does not refresh versions; a versioned record gets none and must be read before a versioned write.
     */
    <T> T create(T entity);

    /**
     * Writes the entity, merging it into the stored document like {@code PersistenceService.set}:
     * stored fields the entity does not map are kept, and a null {@code @CreateTime} is left out so the
     * stored create time survives. The update time is stamped; null fields are written as nulls. A record
     * is not changed: its update time goes only into the write.
     */
    <T> void set(T entity);

    /**
     * Replaces the document with the entity, like {@code PersistenceService.setOverwrite}. A null
     * {@code @CreateTime} is stamped, as the document body is new.
     *
     * @throws UnsupportedOperationException for an entity with a {@code @Version} field: use {@link #set(Object)}
     */
    <T> void setOverwrite(T entity);

    <T> void set(SetAttribute<T> setAttribute);

    <T> void remove(RemoveAttribute<T> removeAttribute);

    <T> void update(final UpdateAttribute<T> updateAttribute);

    void update(String path, String field, Object value);

    /**
     * Updates one field of the document named by its keys. The collection prefix and the parent layout
     * apply, and the field is a Java property name of {@code T}, translated with the naming strategy of the service.
     */
    <T> void update(List<AttributeValue<T, ?>> keys, String field, Object value);

    <T> void delete(T entity);
}
