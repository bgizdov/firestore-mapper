package io.github.bgizdov.firestore.mapper.provider.firestore;

import com.google.cloud.firestore.Firestore;
import io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder;
import io.github.bgizdov.firestore.mapper.query.Query;

public class QueryAdapter {

    public static <T> com.google.cloud.firestore.Query toFirebaseQuery(final Firestore firestore, final Query<T> query) {
        final QueryBuilder<T> queryBuilder = (QueryBuilder<T>) query;
        final String path = queryBuilder.getPath();
        if (queryBuilder.isCollectionGroup()) {
            return queryBuilder.build(firestore.collectionGroup(path));
        }
        return queryBuilder.build(firestore.collection(path));
    }
}
