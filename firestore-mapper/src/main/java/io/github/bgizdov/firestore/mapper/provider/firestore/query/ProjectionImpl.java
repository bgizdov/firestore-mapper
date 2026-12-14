package io.github.bgizdov.firestore.mapper.provider.firestore.query;

import com.google.cloud.firestore.Firestore;
import io.github.bgizdov.firestore.mapper.provider.firestore.PersistenceConfig;
import io.github.bgizdov.firestore.mapper.provider.firestore.QueryAdapter;
import io.github.bgizdov.firestore.mapper.query.Projection;
import io.github.bgizdov.firestore.mapper.util.BeanMapper;
import io.github.bgizdov.firestore.mapper.util.ClassMapper;
import io.github.bgizdov.firestore.mapper.util.PropertyNamingStrategy;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A query plus the properties a record type selects, in component order. The components are checked
 * when the projection is made; their stored names come from the executing service's naming strategy.
 */
public final class ProjectionImpl<T, R> implements Projection<R> {

    private final QueryBuilder<T> query;
    private final Class<R> resultType;
    /** Java names of the selected properties, in record component order. */
    private final List<String> properties;

    ProjectionImpl(final QueryBuilder<T> query, final Class<R> resultType) {
        final BeanMapper<T> mapper = ClassMapper.getBeanMapper(query.getResultType());
        if (resultType.getRecordComponents().length == 0) {
            throw new IllegalArgumentException("Record " + resultType.getSimpleName() + " has no components to project");
        }
        final List<String> fields = new ArrayList<>();
        for (final RecordComponent component : resultType.getRecordComponents()) {
            final String name = component.getName();
            if (mapper.getId().filter(name::equals).isPresent()) {
                throw new IllegalArgumentException("Record component '" + name + "' of "
                    + resultType.getSimpleName() + " is the @Id of " + query.getResultType().getSimpleName()
                    + "; the document id is not a stored field");
            }
            if (!mapper.hasProperty(name)) {
                throw new IllegalArgumentException("Record component '" + name + "' of "
                    + resultType.getSimpleName() + " is not a property of "
                    + query.getResultType().getSimpleName());
            }
            if (mapper.converterFor(name).isPresent()) {
                throw new IllegalArgumentException("Record component '" + name + "' of "
                    + resultType.getSimpleName() + " maps a property of "
                    + query.getResultType().getSimpleName() + " that has @Convert: projections do not support converted properties");
            }
            fields.add(name);
        }
        this.query = query;
        this.resultType = resultType;
        this.properties = Collections.unmodifiableList(fields);
    }

    /** The query the projection runs; it is not modified by the projection. */
    public QueryBuilder<T> getQuery() {
        return query;
    }

    /** The Firestore query to run under {@code config}: the wrapped query with only the selected fields fetched. */
    public com.google.cloud.firestore.Query toFirestoreQuery(final Firestore firestore, final PersistenceConfig config) {
        return QueryAdapter.toFirebaseQuery(firestore, query, config)
            .select(getSelectedFields(config.getNamingStrategy()).toArray(String[]::new));
    }

    @Override
    public Class<R> getResultType() {
        return resultType;
    }

    /** Stored names of the selected fields under {@code strategy}, in record component order. */
    public List<String> getSelectedFields(final PropertyNamingStrategy strategy) {
        final List<String> fields = new ArrayList<>(properties.size());
        properties.forEach(property -> fields.add(strategy.translate(property)));
        return Collections.unmodifiableList(fields);
    }
}
