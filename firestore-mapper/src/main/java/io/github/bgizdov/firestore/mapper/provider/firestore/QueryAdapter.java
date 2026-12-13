package io.github.bgizdov.firestore.mapper.provider.firestore;

import com.google.cloud.firestore.Firestore;
import io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder;
import io.github.bgizdov.firestore.mapper.query.Query;

public class QueryAdapter {

    /** The SDK query for {@code query} under the settings of the service that runs it. */
    public static <T> com.google.cloud.firestore.Query toFirebaseQuery(final Firestore firestore, final Query<T> query,
                                                                        final PersistenceConfig config) {
        final QueryBuilder<T> queryBuilder = (QueryBuilder<T>) query;
        final String path = queryBuilder.resolvePath(config);
        if (queryBuilder.isCollectionGroup()) {
            return queryBuilder.build(firestore.collectionGroup(path), config.getNamingStrategy());
        }
        return queryBuilder.build(firestore.collection(path), config.getNamingStrategy());
    }
}
