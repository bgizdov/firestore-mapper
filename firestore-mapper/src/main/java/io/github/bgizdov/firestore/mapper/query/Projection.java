package io.github.bgizdov.firestore.mapper.query;

/**
 * A query whose results are read into a record holding only some of an entity's properties.
 * Created with {@link Query#project(Class)} and run with {@code PersistenceService.find(Projection)}.
 *
 * @param <R> the record type each result is read into
 */
public interface Projection<R> {

    Class<R> getResultType();
}
