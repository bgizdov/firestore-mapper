package io.github.bgizdov.firestore.mapper.transaction;

import io.github.bgizdov.firestore.mapper.metadata.RemoveAttribute;
import io.github.bgizdov.firestore.mapper.metadata.SetAttribute;
import io.github.bgizdov.firestore.mapper.metadata.UpdateAttribute;

public interface WriteBatch {

    <T> T create(T entity);

    <T> void set(T entity);

    <T> void set(SetAttribute<T> setAttribute);

    <T> void remove(RemoveAttribute<T> removeAttribute);

    <T> void update(final UpdateAttribute<T> updateAttribute);

    void update(String path, String field, Object value);

    <T> void delete(T entity);
}
