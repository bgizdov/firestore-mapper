package io.github.bgizdov.firestore.mapper.provider.firestore.query;

import static com.google.cloud.firestore.Query.Direction.ASCENDING;
import static com.google.cloud.firestore.Query.Direction.DESCENDING;

import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Filter;
import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.Attributes;
import io.github.bgizdov.firestore.mapper.metadata.MapAttribute;
import io.github.bgizdov.firestore.mapper.provider.firestore.EntityHelper;
import io.github.bgizdov.firestore.mapper.query.Projection;
import io.github.bgizdov.firestore.mapper.query.Query;
import io.github.bgizdov.firestore.mapper.util.BeanMapper;
import io.github.bgizdov.firestore.mapper.util.ClassMapper;
import io.github.bgizdov.firestore.mapper.util.PropertyNamingStrategy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.annotation.Nonnull;

abstract class QueryImpl<T> implements Query<T> {

    private final PropertyNamingStrategy namingStrategy;
    private List<Function<com.google.cloud.firestore.Query, com.google.cloud.firestore.Query>> queries;
    // recorded for pages: every orderBy in call order, whether a limit, offset or cursor was set, and the
    // stored names of the last select (null when select was never called)
    private final List<Ordering> orderings = new ArrayList<>();
    private boolean limitOffsetOrCursor;
    private List<String> selectedFields;

    QueryImpl() {
        this.queries = new ArrayList<>();
        this.namingStrategy = EntityHelper.INSTANCE.getPropertyNamingStrategy();
    }

    @Override
    public <X> Query<T> where (Filter filter) {
        queries.add(query -> query.where(filter));
        return this;
    }

    @Override
    public <X> Query<T> whereEqualTo(final Attribute<T, X> field, final X value) {
        whereEqualTo(getNameWithStrategy(field), filterValue(field, value));
        return this;
    }

    @Override
    public <K, V> Query<T> whereEqualTo(final MapAttribute<T, K, V> field, final K key, final V value) {
        return whereEqualTo(getNameWithStrategy(field) + "." + key, value);
    }

    @Override
    public <X> Query<T> whereEqualTo(final String field, final X value) {
        queries.add(query -> query.whereEqualTo(field, value));
        return this;
    }

    @Override
    public <X> Query<T> whereNotEqualTo(final Attribute<T, X> field, final X value) {
        whereNotEqualTo(getNameWithStrategy(field), filterValue(field, value));
        return this;
    }

    @Override
    public <K, V> Query<T> whereNotEqualTo(final MapAttribute<T, K, V> field, final K key, final V value) {
        return whereNotEqualTo(getNameWithStrategy(field) + "." + key, value);
    }

    @Override
    public <X> Query<T> whereNotEqualTo(final String field, final X value) {
        queries.add(query -> query.whereNotEqualTo(field, value));
        return this;
    }

    @Override
    public <X> Query<T> whereGreaterThan(final Attribute<T, X> field, final X value) {
        whereGreaterThan(getNameWithStrategy(field), filterValue(field, value));
        return this;
    }

    @Override
    public <X> Query<T> whereGreaterThan(final String field, final X value) {
        queries.add(query -> query.whereGreaterThan(field, value));
        return this;
    }

    @Override
    public <X> Query<T> whereGreaterThanOrEqualTo(final Attribute<T, X> field, final X value) {
        whereGreaterThanOrEqualTo(getNameWithStrategy(field), filterValue(field, value));
        return this;
    }

    @Override
    public <X> Query<T> whereGreaterThanOrEqualTo(final String field, final X value) {
        queries.add(query -> query.whereGreaterThanOrEqualTo(field, value));
        return this;
    }

    @Override
    public <X> Query<T> whereLessThan(final Attribute<T, X> field, final X value) {
        whereLessThan(getNameWithStrategy(field), filterValue(field, value));
        return this;
    }

    @Override
    public <X> Query<T> whereLessThan(final String field, final X value) {
        queries.add(query -> query.whereLessThan(field, value));
        return this;
    }

    @Override
    public <X> Query<T> whereLessThanOrEqualTo(final Attribute<T, X> field, final X value) {
        whereLessThanOrEqualTo(getNameWithStrategy(field), filterValue(field, value));
        return this;
    }

    @Override
    public <X> Query<T> whereLessThanOrEqualTo(final String field, final X value) {
        queries.add(query -> query.whereLessThanOrEqualTo(field, value));
        return this;
    }

    @Override
    public <X> Query<T> whereArrayContains(final Attribute<T, X> field, final Object value) {
        whereArrayContains(getNameWithStrategy(field), filterElement(field, value));
        return this;
    }

    @Override
    public Query<T> whereArrayContains(final String field, final Object value) {
        queries.add(query -> query.whereArrayContains(field, value));
        return this;
    }

    @Override
    public <X> Query<T> whereArrayContainsAny(final Attribute<T, X> field, final List<Object> values) {
        whereArrayContainsAny(getNameWithStrategy(field), filterElements(field, values));
        return this;
    }

    @Override
    public Query<T> whereArrayContainsAny(final String field, final List<Object> values) {
        queries.add(query -> query.whereArrayContainsAny(field, values));
        return this;
    }

    @Override
    public <X> Query<T> whereIn(final Attribute<T, X> field, final List<X> values) {
        whereIn(getNameWithStrategy(field), filterValues(field, values));
        return this;
    }

    @Override
    public Query<T> whereIn(final String field, final List<?> values) {
        queries.add(query -> query.whereIn(field, values));
        return this;
    }

    @Override
    public <X> Query<T> whereNotIn(final Attribute<T, X> field, final List<X> values) {
        whereNotIn(getNameWithStrategy(field), filterValues(field, values));
        return this;
    }

    private <X> BeanMapper<T> beanMapper(Attribute<T, X> field) {
        return ClassMapper.getBeanMapper(Attributes.requireFilled(field).getDeclaringType());
    }

    private <X> Object filterValue(Attribute<T, X> field, Object value) {
        return beanMapper(field).toFilterValue(field.getName(), value);
    }

    private <X> Object filterElement(Attribute<T, X> field, Object value) {
        return beanMapper(field).toFilterElement(field.getName(), value);
    }

    // in / not-in: each given value is a whole field value
    private <X> List<Object> filterValues(Attribute<T, X> field, List<?> values) {
        final BeanMapper<T> mapper = beanMapper(field);
        return values.stream().map(v -> mapper.toFilterValue(field.getName(), v)).collect(Collectors.toList());
    }

    // array-contains-any: each given value is one array element
    private <X> List<Object> filterElements(Attribute<T, X> field, List<?> values) {
        final BeanMapper<T> mapper = beanMapper(field);
        return values.stream().map(v -> mapper.toFilterElement(field.getName(), v)).collect(Collectors.toList());
    }

    // a null attribute keeps failing when the query is built, not when orderBy is called
    private <X> String storedNameOrNull(Attribute<T, X> field) {
        return field == null ? null : getNameWithStrategy(field);
    }

    // the @Version is never stored: a filter, ordering or selection on it would silently match nothing
    private <X> String getNameWithStrategy(Attribute<T, X> field) {
        beanMapper(field).requireNotVersion(field.getName());
        return namingStrategy.translate(field.getName());
    }

    @Override
    public Query<T> whereNotIn(final String field, final List<?> values) {
        queries.add(query -> query.whereNotIn(field, values));
        return this;
    }

    @Override
    public Query<T> limit(final int limit) {
        limitOffsetOrCursor = true;
        queries.add(query -> query.limit(limit));
        return this;
    }

    @Override
    public Query<T> endAt(final Object... values) {
        limitOffsetOrCursor = true;
        queries.add(query -> query.endAt(values));
        return this;
    }

    @Override
    public Query<T> endBefore(final Object... values) {
        limitOffsetOrCursor = true;
        queries.add(query -> query.endBefore(values));
        return this;
    }

    @Override
    public Query<T> offset(final int offset) {
        limitOffsetOrCursor = true;
        queries.add(query -> query.offset(offset));
        return this;
    }

    @Override
    public <X> Query<T> orderBy(final Attribute<T, X> attribute) {
        orderings.add(new Ordering(storedNameOrNull(attribute), ASCENDING));
        queries.add(query -> query.orderBy(getNameWithStrategy(attribute)));
        return this;
    }

    @Override
    public <X> Query<T> orderByDesc(final Attribute<T, X> attribute) {
        orderings.add(new Ordering(storedNameOrNull(attribute), DESCENDING));
        queries.add(query -> query.orderBy(getNameWithStrategy(attribute), DESCENDING));
        return this;
    }

    @Override
    public Query<T> orderBy(final String field) {
        orderings.add(new Ordering(field, ASCENDING));
        queries.add(query -> query.orderBy(field));
        return this;
    }

    @Override
    public Query<T> orderByDesc(final String field) {
        orderings.add(new Ordering(field, DESCENDING));
        queries.add(query -> query.orderBy(field, DESCENDING));
        return this;
    }

    @SafeVarargs
    @Override
    public final Query<T> select(final Attribute<T, ?>... attributes) {
        final String[] fields = Arrays.stream(attributes).map(this::getNameWithStrategy).toArray(String[]::new);
        selectedFields = Collections.unmodifiableList(Arrays.asList(fields.clone()));
        queries.add(query -> query.select(fields));
        return this;
    }

    @Override
    public Query<T> select(final String... fields) {
        selectedFields = fields == null ? null : Collections.unmodifiableList(Arrays.asList(fields.clone()));
        queries.add(query -> query.select(fields));
        return this;
    }

    /** Every orderBy call, in call order, with stored field paths. Internal: not part of the supported API. */
    public List<Ordering> getOrderings() {
        return List.copyOf(orderings);
    }

    /**
     * Whether limit, offset, startAt, startAfter, endAt or endBefore was called.
     * Internal: not part of the supported API.
     */
    public boolean hasLimitOffsetOrCursor() {
        return limitOffsetOrCursor;
    }

    /**
     * Stored names of the fields the last select fetches, or null when select was never called.
     * Internal: not part of the supported API.
     */
    public List<String> getSelectedFields() {
        return selectedFields;
    }

    @Override
    public Query<T> startAfter(final Object... values) {
        limitOffsetOrCursor = true;
        queries.add(query -> query.startAfter(values));
        return this;
    }

    @Override
    public Query<T> startAfter(@Nonnull final DocumentSnapshot snapshot) {
        limitOffsetOrCursor = true;
        queries.add(query -> query.startAfter(snapshot));
        return this;
    }

    @Override
    public Query<T> startAt(final Object... values) {
        limitOffsetOrCursor = true;
        queries.add(query -> query.startAt(values));
        return this;
    }

    @Override
    public <R extends Record> Projection<R> project(final Class<R> type) {
        return new ProjectionImpl<>((QueryBuilder<T>) this, type);
    }

    public com.google.cloud.firestore.Query build(final com.google.cloud.firestore.Query query) {

        Stream<com.google.cloud.firestore.Query> out = Stream.of(query);
        for (Function<com.google.cloud.firestore.Query, com.google.cloud.firestore.Query> queryFunction : queries) {
            out = out.map(queryFunction);
        }

        return out.findFirst().orElseThrow(RuntimeException::new);
    }
}
