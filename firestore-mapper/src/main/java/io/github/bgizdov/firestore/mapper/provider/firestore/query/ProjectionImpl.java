package io.github.bgizdov.firestore.mapper.provider.firestore.query;

import com.google.cloud.firestore.Firestore;
import io.github.bgizdov.firestore.mapper.provider.firestore.EntityHelper;
import io.github.bgizdov.firestore.mapper.provider.firestore.QueryAdapter;
import io.github.bgizdov.firestore.mapper.query.Projection;
import io.github.bgizdov.firestore.mapper.util.BeanMapper;
import io.github.bgizdov.firestore.mapper.util.ClassMapper;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A query plus the stored names of the fields a record type selects, in component order. */
public final class ProjectionImpl<T, R> implements Projection<R> {

    private final QueryBuilder<T> query;
    private final Class<R> resultType;
    private final List<String> selectedFields;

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
            // the naming strategy in force now, as QueryImpl uses for attributes; BeanMapper.storedName
            // would use the strategy cached when the mapper was first built
            fields.add(EntityHelper.INSTANCE.getPropertyNamingStrategy().translate(name));
        }
        this.query = query;
        this.resultType = resultType;
        this.selectedFields = Collections.unmodifiableList(fields);
    }

    /** The query the projection runs; it is not modified by the projection. */
    public QueryBuilder<T> getQuery() {
        return query;
    }

    /** The Firestore query to run: the wrapped query with only the selected fields fetched. */
    public com.google.cloud.firestore.Query toFirestoreQuery(final Firestore firestore) {
        return QueryAdapter.toFirebaseQuery(firestore, query).select(selectedFields.toArray(String[]::new));
    }

    @Override
    public Class<R> getResultType() {
        return resultType;
    }

    /** Stored names of the selected fields, in record component order. */
    public List<String> getSelectedFields() {
        return selectedFields;
    }
}
