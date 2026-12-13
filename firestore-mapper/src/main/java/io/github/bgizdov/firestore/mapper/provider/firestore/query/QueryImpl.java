package io.github.bgizdov.firestore.mapper.provider.firestore.query;

import static com.google.cloud.firestore.Query.Direction.ASCENDING;
import static com.google.cloud.firestore.Query.Direction.DESCENDING;

import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Filter;
import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.Attributes;
import io.github.bgizdov.firestore.mapper.metadata.MapAttribute;
import io.github.bgizdov.firestore.mapper.query.Projection;
import io.github.bgizdov.firestore.mapper.query.Query;
import io.github.bgizdov.firestore.mapper.util.BeanMapper;
import io.github.bgizdov.firestore.mapper.util.ClassMapper;
import io.github.bgizdov.firestore.mapper.util.PropertyNamingStrategy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import javax.annotation.Nonnull;

/**
 * The conditions, orderings and selection of a query, recorded without any settings. An attribute is
 * checked when it is given (filled, not the {@code @Version}, filter values converted) and kept by its
 * Java name; the service that runs the query translates it with its own naming strategy.
 */
abstract class QueryImpl<T> implements Query<T> {

    /** One recorded call, applied to the SDK query under the executing service's naming strategy. */
    @FunctionalInterface
    private interface Step {
        com.google.cloud.firestore.Query apply(com.google.cloud.firestore.Query query, PropertyNamingStrategy strategy);
    }

    /**
     * A field as recorded: a Java attribute name the executing service translates, or a stored name
     * given as text and used as given. A null name stays null.
     */
    private record Field(String name, boolean attribute) {
        String resolve(final PropertyNamingStrategy strategy) {
            return attribute && name != null ? strategy.translate(name) : name;
        }
    }

    private record PendingOrdering(Field field, com.google.cloud.firestore.Query.Direction direction) {
        Ordering resolve(final PropertyNamingStrategy strategy) {
            return new Ordering(field.resolve(strategy), direction);
        }
    }

    private final List<Step> queries = new ArrayList<>();
    // recorded for pages: every orderBy in call order, whether a limit, offset or cursor was set, and the
    // fields of the last select (null when select was never called)
    private final List<PendingOrdering> orderings = new ArrayList<>();
    private boolean limitOffsetOrCursor;
    private List<Field> selectedFields;

    QueryImpl() {
    }

    private Query<T> add(final Step step) {
        queries.add(step);
        return this;
    }

    @Override
    public <X> Query<T> where (Filter filter) {
        return add((query, strategy) -> query.where(filter));
    }

    @Override
    public <X> Query<T> whereEqualTo(final Attribute<T, X> field, final X value) {
        final String name = storedField(field);
        final Object stored = filterValue(field, value);
        return add((query, strategy) -> query.whereEqualTo(strategy.translate(name), stored));
    }

    @Override
    public <K, V> Query<T> whereEqualTo(final MapAttribute<T, K, V> field, final K key, final V value) {
        final String name = storedField(field);
        return add((query, strategy) -> query.whereEqualTo(strategy.translate(name) + "." + key, value));
    }

    @Override
    public <X> Query<T> whereEqualTo(final String field, final X value) {
        return add((query, strategy) -> query.whereEqualTo(field, value));
    }

    @Override
    public <X> Query<T> whereNotEqualTo(final Attribute<T, X> field, final X value) {
        final String name = storedField(field);
        final Object stored = filterValue(field, value);
        return add((query, strategy) -> query.whereNotEqualTo(strategy.translate(name), stored));
    }

    @Override
    public <K, V> Query<T> whereNotEqualTo(final MapAttribute<T, K, V> field, final K key, final V value) {
        final String name = storedField(field);
        return add((query, strategy) -> query.whereNotEqualTo(strategy.translate(name) + "." + key, value));
    }

    @Override
    public <X> Query<T> whereNotEqualTo(final String field, final X value) {
        return add((query, strategy) -> query.whereNotEqualTo(field, value));
    }

    @Override
    public <X> Query<T> whereGreaterThan(final Attribute<T, X> field, final X value) {
        final String name = storedField(field);
        final Object stored = filterValue(field, value);
        return add((query, strategy) -> query.whereGreaterThan(strategy.translate(name), stored));
    }

    @Override
    public <X> Query<T> whereGreaterThan(final String field, final X value) {
        return add((query, strategy) -> query.whereGreaterThan(field, value));
    }

    @Override
    public <X> Query<T> whereGreaterThanOrEqualTo(final Attribute<T, X> field, final X value) {
        final String name = storedField(field);
        final Object stored = filterValue(field, value);
        return add((query, strategy) -> query.whereGreaterThanOrEqualTo(strategy.translate(name), stored));
    }

    @Override
    public <X> Query<T> whereGreaterThanOrEqualTo(final String field, final X value) {
        return add((query, strategy) -> query.whereGreaterThanOrEqualTo(field, value));
    }

    @Override
    public <X> Query<T> whereLessThan(final Attribute<T, X> field, final X value) {
        final String name = storedField(field);
        final Object stored = filterValue(field, value);
        return add((query, strategy) -> query.whereLessThan(strategy.translate(name), stored));
    }

    @Override
    public <X> Query<T> whereLessThan(final String field, final X value) {
        return add((query, strategy) -> query.whereLessThan(field, value));
    }

    @Override
    public <X> Query<T> whereLessThanOrEqualTo(final Attribute<T, X> field, final X value) {
        final String name = storedField(field);
        final Object stored = filterValue(field, value);
        return add((query, strategy) -> query.whereLessThanOrEqualTo(strategy.translate(name), stored));
    }

    @Override
    public <X> Query<T> whereLessThanOrEqualTo(final String field, final X value) {
        return add((query, strategy) -> query.whereLessThanOrEqualTo(field, value));
    }

    @Override
    public <X> Query<T> whereArrayContains(final Attribute<T, X> field, final Object value) {
        final String name = storedField(field);
        final Object stored = filterElement(field, value);
        return add((query, strategy) -> query.whereArrayContains(strategy.translate(name), stored));
    }

    @Override
    public Query<T> whereArrayContains(final String field, final Object value) {
        return add((query, strategy) -> query.whereArrayContains(field, value));
    }

    @Override
    public <X> Query<T> whereArrayContainsAny(final Attribute<T, X> field, final List<Object> values) {
        final String name = storedField(field);
        final List<Object> stored = filterElements(field, values);
        return add((query, strategy) -> query.whereArrayContainsAny(strategy.translate(name), stored));
    }

    @Override
    public Query<T> whereArrayContainsAny(final String field, final List<Object> values) {
        return add((query, strategy) -> query.whereArrayContainsAny(field, values));
    }

    @Override
    public <X> Query<T> whereIn(final Attribute<T, X> field, final List<X> values) {
        final String name = storedField(field);
        final List<Object> stored = filterValues(field, values);
        return add((query, strategy) -> query.whereIn(strategy.translate(name), stored));
    }

    @Override
    public Query<T> whereIn(final String field, final List<?> values) {
        return add((query, strategy) -> query.whereIn(field, values));
    }

    @Override
    public <X> Query<T> whereNotIn(final Attribute<T, X> field, final List<X> values) {
        final String name = storedField(field);
        final List<Object> stored = filterValues(field, values);
        return add((query, strategy) -> query.whereNotIn(strategy.translate(name), stored));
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

    // the Java name of a stored property; the @Version is never stored, so a filter, ordering or
    // selection on it would silently match nothing
    private <X> String storedField(Attribute<T, X> field) {
        beanMapper(field).requireNotVersion(field.getName());
        return field.getName();
    }

    // a null attribute keeps failing when the query is built, not when orderBy is called
    private <X> Query<T> orderBy(final Attribute<T, X> attribute,
                                 final com.google.cloud.firestore.Query.Direction direction) {
        final String name = attribute == null ? null : storedField(attribute);
        orderings.add(new PendingOrdering(new Field(name, true), direction));
        return add((query, strategy) -> query.orderBy(strategy.translate(storedField(attribute)), direction));
    }

    @Override
    public Query<T> whereNotIn(final String field, final List<?> values) {
        return add((query, strategy) -> query.whereNotIn(field, values));
    }

    @Override
    public Query<T> limit(final int limit) {
        limitOffsetOrCursor = true;
        return add((query, strategy) -> query.limit(limit));
    }

    @Override
    public Query<T> endAt(final Object... values) {
        limitOffsetOrCursor = true;
        return add((query, strategy) -> query.endAt(values));
    }

    @Override
    public Query<T> endBefore(final Object... values) {
        limitOffsetOrCursor = true;
        return add((query, strategy) -> query.endBefore(values));
    }

    @Override
    public Query<T> offset(final int offset) {
        limitOffsetOrCursor = true;
        return add((query, strategy) -> query.offset(offset));
    }

    @Override
    public <X> Query<T> orderBy(final Attribute<T, X> attribute) {
        return orderBy(attribute, ASCENDING);
    }

    @Override
    public <X> Query<T> orderByDesc(final Attribute<T, X> attribute) {
        return orderBy(attribute, DESCENDING);
    }

    @Override
    public Query<T> orderBy(final String field) {
        orderings.add(new PendingOrdering(new Field(field, false), ASCENDING));
        return add((query, strategy) -> query.orderBy(field));
    }

    @Override
    public Query<T> orderByDesc(final String field) {
        orderings.add(new PendingOrdering(new Field(field, false), DESCENDING));
        return add((query, strategy) -> query.orderBy(field, DESCENDING));
    }

    @SafeVarargs
    @Override
    public final Query<T> select(final Attribute<T, ?>... attributes) {
        final List<Field> fields = Arrays.stream(attributes)
                .map(attribute -> new Field(storedField(attribute), true))
                .collect(Collectors.toUnmodifiableList());
        selectedFields = fields;
        return add((query, strategy) -> query.select(resolve(fields, strategy).toArray(String[]::new)));
    }

    @Override
    public Query<T> select(final String... fields) {
        final String[] copy = fields == null ? null : fields.clone();
        selectedFields = copy == null ? null
                : Arrays.stream(copy).map(field -> new Field(field, false)).collect(Collectors.toUnmodifiableList());
        return add((query, strategy) -> query.select(copy));
    }

    private static List<String> resolve(final List<Field> fields, final PropertyNamingStrategy strategy) {
        final List<String> resolved = new ArrayList<>(fields.size());
        fields.forEach(field -> resolved.add(field.resolve(strategy)));
        return Collections.unmodifiableList(resolved);
    }

    /**
     * Every orderBy call, in call order, with the stored field paths {@code strategy} gives.
     * Internal: not part of the supported API.
     */
    public List<Ordering> getOrderings(final PropertyNamingStrategy strategy) {
        return orderings.stream().map(ordering -> ordering.resolve(strategy)).collect(Collectors.toUnmodifiableList());
    }

    /**
     * Whether limit, offset, startAt, startAfter, endAt or endBefore was called.
     * Internal: not part of the supported API.
     */
    public boolean hasLimitOffsetOrCursor() {
        return limitOffsetOrCursor;
    }

    /**
     * Stored names, under {@code strategy}, of the fields the last select fetches, or null when select
     * was never called. Internal: not part of the supported API.
     */
    public List<String> getSelectedFields(final PropertyNamingStrategy strategy) {
        return selectedFields == null ? null : resolve(selectedFields, strategy);
    }

    @Override
    public Query<T> startAfter(final Object... values) {
        limitOffsetOrCursor = true;
        return add((query, strategy) -> query.startAfter(values));
    }

    @Override
    public Query<T> startAfter(@Nonnull final DocumentSnapshot snapshot) {
        limitOffsetOrCursor = true;
        return add((query, strategy) -> query.startAfter(snapshot));
    }

    @Override
    public Query<T> startAt(final Object... values) {
        limitOffsetOrCursor = true;
        return add((query, strategy) -> query.startAt(values));
    }

    @Override
    public <R extends Record> Projection<R> project(final Class<R> type) {
        return new ProjectionImpl<>((QueryBuilder<T>) this, type);
    }

    /**
     * Applies the recorded calls to {@code query}, translating attribute names with {@code strategy}.
     * Internal: services call it to run the query.
     */
    public com.google.cloud.firestore.Query build(final com.google.cloud.firestore.Query query,
                                                  final PropertyNamingStrategy strategy) {
        com.google.cloud.firestore.Query built = query;
        for (final Step step : queries) {
            built = step.apply(built, strategy);
        }
        return built;
    }
}
