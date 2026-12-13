package io.github.bgizdov.firestore.mapper.transaction;

import io.github.bgizdov.firestore.mapper.metadata.AttributeValue;
import io.github.bgizdov.firestore.mapper.metadata.RemoveAttribute;
import io.github.bgizdov.firestore.mapper.metadata.SetAttribute;
import io.github.bgizdov.firestore.mapper.metadata.UpdateAttribute;

import java.util.List;

public interface WriteBatch {

    <T> T create(T entity);

    <T> void set(T entity);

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
