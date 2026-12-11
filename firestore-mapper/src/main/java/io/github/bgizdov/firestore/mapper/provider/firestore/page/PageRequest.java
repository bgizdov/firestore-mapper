package io.github.bgizdov.firestore.mapper.provider.firestore.page;

import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.FieldPath;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.QueryDocumentSnapshot;
import io.github.bgizdov.firestore.mapper.exception.PersistenceException;
import io.github.bgizdov.firestore.mapper.provider.firestore.QueryAdapter;
import io.github.bgizdov.firestore.mapper.provider.firestore.query.Ordering;
import io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder;
import io.github.bgizdov.firestore.mapper.query.Page;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Pages through a query in its explicit ordering, with the document id as the final tie-breaker so equal
 * values are neither skipped nor repeated.
 *
 * @param <R> the type each document is read into
 */
public final class PageRequest<R> {

    private final Firestore firestore;
    private final QueryBuilder<?> query;
    private final List<String> fetchedFields;
    private final Function<DocumentSnapshot, R> reader;
    private final int size;
    private final List<Ordering> orderings;

    /**
     * @param selection stored names of the fields to fetch, or null to fetch whole documents
     * @throws IllegalArgumentException if size is below 1, the query has no explicit orderBy, or it sets a limit,
     *     offset or cursor
     */
    public PageRequest(final Firestore firestore, final QueryBuilder<?> query, final List<String> selection,
                       final Function<DocumentSnapshot, R> reader, final int size) {
        if (size < 1) {
            throw new IllegalArgumentException("Page size must be at least 1, got " + size);
        }
        final List<Ordering> queryOrderings = query.getOrderings();
        if (queryOrderings.isEmpty()) {
            throw new IllegalArgumentException("A paged query needs at least one explicit orderBy");
        }
        if (query.hasLimitOffsetOrCursor()) {
            throw new IllegalArgumentException(
                "A paged query must not set limit, offset, startAt, startAfter, endAt or endBefore");
        }
        this.firestore = firestore;
        this.query = query;
        this.reader = reader;
        this.size = size;
        this.orderings = queryOrderings;
        this.fetchedFields = selection == null ? null : withOrderingFields(selection, queryOrderings);
    }

    /** The first page. */
    public Page<R> first() {
        return fetch(null);
    }

    /**
     * The page a token from an earlier page of the same query starts.
     *
     * @throws IllegalArgumentException if the token is blank, does not decode, or holds another ordering
     */
    public Page<R> resume(final String token) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("Page token must not be null or blank");
        }
        return fetch(PageToken.decode(token, orderings, firestore));
    }

    /** The values of the orderings, in order, read from a document's stored fields. */
    static List<Object> cursorValues(final List<Ordering> orderings, final Function<String, Object> storedValue) {
        final List<Object> values = new ArrayList<>(orderings.size());
        for (final Ordering ordering : orderings) {
            final Object value = storedValue.apply(ordering.fieldPath());
            if (!PageToken.supports(value)) {
                throw new IllegalArgumentException("Cannot page on ordering field '" + ordering.fieldPath()
                    + "': a page token cannot hold its value of type " + typeName(value));
            }
            values.add(value);
        }
        return values;
    }

    /** The query for the page after {@code cursor}, or the first page when it is null; fetches one extra. */
    com.google.cloud.firestore.Query toFirestoreQuery(final PageToken cursor) {
        com.google.cloud.firestore.Query built = QueryAdapter.toFirebaseQuery(firestore, query);
        if (fetchedFields != null) {
            built = built.select(fetchedFields.toArray(String[]::new));
        }
        built = built.orderBy(FieldPath.documentId(), orderings.get(orderings.size() - 1).direction());
        if (cursor != null) {
            final List<Object> values = new ArrayList<>(cursor.values());
            values.add(cursor.document());
            try {
                built = built.startAfter(values.toArray());
            } catch (IllegalArgumentException e) {
                // e.g. a document outside the queried collection
                throw new IllegalArgumentException("Invalid page token");
            }
        }
        return built.limit(size + 1);
    }

    private Page<R> fetch(final PageToken cursor) {
        final List<QueryDocumentSnapshot> documents;
        try {
            documents = toFirestoreQuery(cursor).get().get().getDocuments();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new PersistenceException(e);
        } catch (ExecutionException e) {
            throw new PersistenceException(e);
        }
        final List<QueryDocumentSnapshot> onPage = documents.subList(0, Math.min(size, documents.size()));
        final List<R> items = onPage.stream().map(reader).collect(Collectors.toList());
        PageToken next = null;
        if (documents.size() > size) {
            final QueryDocumentSnapshot last = onPage.get(onPage.size() - 1);
            next = new PageToken(orderings, cursorValues(orderings, last::get), last.getReference());
        }
        return new PageImpl<>(items, next, this::fetch);
    }

    private static List<String> withOrderingFields(final List<String> selection, final List<Ordering> orderings) {
        final Set<String> fields = new LinkedHashSet<>(selection);
        orderings.forEach(ordering -> fields.add(ordering.fieldPath()));
        return List.copyOf(fields);
    }

    private static String typeName(final Object value) {
        if (value instanceof Map) {
            return "Map";
        }
        if (value instanceof List) {
            return "List";
        }
        return value.getClass().getSimpleName();
    }
}
