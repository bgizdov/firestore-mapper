package io.github.bgizdov.firestore.mapper.query;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

/**
 * One page of a query's results, read with {@code PersistenceService.page(...)}.
 *
 * <p>The page token is URL-safe text holding the query's ordering, the last document's ordering values and its
 * path. It is not encrypted or signed: a client can read and edit it. It cannot widen the results, since the
 * filters always come from the query it is passed with; it only moves where the next page starts.
 *
 * @param <T> the type of each item
 */
public interface Page<T> {

    /** The items on this page, in query order. */
    List<T> getItems();

    /** Whether at least one more item follows this page. */
    boolean hasNext();

    /**
     * Fetches the next page.
     *
     * @throws NoSuchElementException if this is the last page
     */
    Page<T> next();

    /** A token that resumes the query at the next page, empty when this is the last page. */
    Optional<String> nextPageToken();
}
