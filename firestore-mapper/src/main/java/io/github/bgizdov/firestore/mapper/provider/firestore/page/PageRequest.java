package io.github.bgizdov.firestore.mapper.provider.firestore.page;

import com.google.cloud.firestore.DocumentReference;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.FieldPath;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.QueryDocumentSnapshot;
import io.github.bgizdov.firestore.mapper.exception.PersistenceException;
import io.github.bgizdov.firestore.mapper.provider.firestore.PersistenceConfig;
import io.github.bgizdov.firestore.mapper.provider.firestore.QueryAdapter;
import io.github.bgizdov.firestore.mapper.provider.firestore.query.Ordering;
import io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder;
import io.github.bgizdov.firestore.mapper.query.Page;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Pages through a query in its explicit ordering, with the document id as the final tie-breaker so equal
 * values are neither skipped nor repeated. The query is built once, when the request is made, with the settings
 * of the service that runs it, so changing the query builder afterwards does not change the pages.
 *
 * @param <R> the type each document is read into
 */
public final class PageRequest<R> {

    /** The field path Firestore uses for the document id, as {@code orderBy("__name__")} records it. */
    static final String DOCUMENT_ID = FieldPath.documentId().toString();

    private final Firestore firestore;
    private final com.google.cloud.firestore.Query baseQuery;
    private final Function<DocumentSnapshot, R> reader;
    private final int size;
    private final List<Ordering> orderings;

    /**
     * @param config the settings of the service that runs the query: its prefix and naming strategy
     * @param selection stored names of the fields to fetch, or null to fetch whole documents
     * @throws IllegalArgumentException if size is below 1, the query has no explicit orderBy, or it sets a limit,
     *     offset or cursor
     * @throws PersistenceException if the query cannot be built
     */
    public PageRequest(final Firestore firestore, final PersistenceConfig config, final QueryBuilder<?> query,
                       final List<String> selection, final Function<DocumentSnapshot, R> reader, final int size) {
        if (size < 1) {
            throw new IllegalArgumentException("Page size must be at least 1, got " + size);
        }
        final List<Ordering> queryOrderings = query.getOrderings(config.getNamingStrategy());
        if (queryOrderings.isEmpty()) {
            throw new IllegalArgumentException("A paged query needs at least one explicit orderBy");
        }
        if (query.hasLimitOffsetOrCursor()) {
            throw new IllegalArgumentException(
                "A paged query must not set limit, offset, startAt, startAfter, endAt or endBefore");
        }
        this.firestore = firestore;
        this.reader = reader;
        this.size = size;
        this.orderings = queryOrderings;
        try {
            this.baseQuery = baseQuery(firestore, config, query, selection, queryOrderings);
        } catch (RuntimeException e) {
            throw new PersistenceException(e);
        }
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

    /** Whether the ordering is on the document id. */
    static boolean isDocumentId(final Ordering ordering) {
        return DOCUMENT_ID.equals(ordering.fieldPath());
    }

    /**
     * The values of the orderings, in order: a document id ordering takes the document's reference, any other
     * ordering its stored field value.
     *
     * @throws PersistenceException if a stored value cannot be held in a page token, such as a map or a list
     */
    static List<Object> cursorValues(final List<Ordering> orderings, final Function<String, Object> storedValue,
                                     final DocumentReference document) {
        final List<Object> values = new ArrayList<>(orderings.size());
        for (final Ordering ordering : orderings) {
            if (isDocumentId(ordering)) {
                values.add(document);
                continue;
            }
            final Object value = storedValue.apply(ordering.fieldPath());
            if (!PageToken.supports(value)) {
                throw new PersistenceException("Cannot page on ordering field '" + ordering.fieldPath()
                    + "': a page token cannot hold its value of type " + typeName(value));
            }
            values.add(value);
        }
        return values;
    }

    /**
     * The query for the page after {@code cursor}, or the first page when it is null; fetches one extra.
     *
     * @throws IllegalArgumentException if Firestore rejects the cursor, e.g. a document outside the collection
     */
    com.google.cloud.firestore.Query toFirestoreQuery(final PageToken cursor) {
        com.google.cloud.firestore.Query built = baseQuery;
        if (cursor != null) {
            final List<Object> values = new ArrayList<>(cursor.values());
            if (!hasDocumentIdOrdering(orderings)) {
                values.add(cursor.document());
            }
            try {
                built = built.startAfter(values.toArray());
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Invalid page token");
            }
        }
        return built.limit(size + 1);
    }

    // the user's query, its selection plus the ordering fields, and the document id tie-breaker unless the
    // query already orders on the document id (Firestore allows no ordering after it)
    private static com.google.cloud.firestore.Query baseQuery(final Firestore firestore, final PersistenceConfig config,
                                                              final QueryBuilder<?> query,
                                                              final List<String> selection,
                                                              final List<Ordering> orderings) {
        com.google.cloud.firestore.Query built = QueryAdapter.toFirebaseQuery(firestore, query, config);
        if (selection != null) {
            built = built.select(withOrderingFields(selection, orderings).toArray(String[]::new));
        }
        if (!hasDocumentIdOrdering(orderings)) {
            built = built.orderBy(FieldPath.documentId(), orderings.get(orderings.size() - 1).direction());
        }
        return built;
    }

    // every failure while fetching and reading a page is a PersistenceException, as for find(query)
    private Page<R> fetch(final PageToken cursor) {
        final com.google.cloud.firestore.Query pageQuery = toFirestoreQuery(cursor);
        try {
            final List<QueryDocumentSnapshot> documents = pageQuery.get().get().getDocuments();
            final List<QueryDocumentSnapshot> onPage = documents.subList(0, Math.min(size, documents.size()));
            final List<R> items = onPage.stream().map(reader).collect(Collectors.toList());
            PageToken next = null;
            if (documents.size() > size) {
                final QueryDocumentSnapshot last = onPage.get(onPage.size() - 1);
                next = new PageToken(orderings, cursorValues(orderings, last::get, last.getReference()),
                    last.getReference());
            }
            return new PageImpl<>(items, next, this::fetch);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new PersistenceException(e);
        } catch (PersistenceException e) {
            throw e;
        } catch (Exception e) {
            throw new PersistenceException(e);
        }
    }

    private static boolean hasDocumentIdOrdering(final List<Ordering> orderings) {
        return orderings.stream().anyMatch(PageRequest::isDocumentId);
    }

    private static List<String> withOrderingFields(final List<String> selection, final List<Ordering> orderings) {
        final Set<String> fields = new LinkedHashSet<>(selection);
        orderings.stream().filter(ordering -> !isDocumentId(ordering))
            .forEach(ordering -> fields.add(ordering.fieldPath()));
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
