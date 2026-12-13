package io.github.bgizdov.firestore.mapper.provider.firestore;

import com.google.cloud.firestore.DocumentReference;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.Query;
import io.github.bgizdov.firestore.mapper.exception.PersistenceException;
import io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder;
import io.github.bgizdov.firestore.mapper.transaction.Transaction;

import io.github.bgizdov.firestore.mapper.util.ClassMapperHelper;
import io.github.bgizdov.firestore.mapper.util.PropertyNamingStrategy;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

public class TransactionImpl extends WriteBatchImpl implements Transaction {

    private final Firestore firestore;
    private final com.google.cloud.firestore.Transaction transaction;
    private final EntityHelper entityHelper;
    private final PersistenceConfig config;
    private final PropertyNamingStrategy namingStrategy;

    /** A transaction that reads and writes with the settings of the service that runs it. */
    TransactionImpl(final Firestore firestore, final com.google.cloud.firestore.Transaction transaction,
                    final PersistenceConfig config) {
        super(firestore, transaction, config);
        this.firestore = firestore;
        this.transaction = transaction;
        this.entityHelper = new EntityHelperImpl(config);
        this.config = config;
        this.namingStrategy = config.getNamingStrategy();
    }

    @Override
    public <T> List<T> get(final io.github.bgizdov.firestore.mapper.query.Query<T> queryBuilder) {
        try {
            final Query query = QueryAdapter.toFirebaseQuery(firestore, queryBuilder, config);
            return transaction
                    .get(query)
                    .get()
                    .getDocuments()
                    .stream()
                    .map(doc -> {
                        final T object = ClassMapperHelper.toObject(queryBuilder.getResultType(), doc, namingStrategy);
                        entityHelper.setId(object, doc.getId());
                        return object;
                    })
                    .collect(Collectors.toList());
        } catch (final Exception e) {
            throw new PersistenceException(e);
        }
    }

    @Override
    public <T> Optional<T> findById(final io.github.bgizdov.firestore.mapper.query.Query<T> query) {
        try {
            final QueryBuilder<T> queryBuilder = (QueryBuilder<T>) query;
            final DocumentReference document = firestore.document(queryBuilder.resolvePath(config));
            final DocumentSnapshot documentSnapshot = transaction.get(document).get();
            final T object = ClassMapperHelper.toObject(queryBuilder.getResultType(), documentSnapshot, namingStrategy);
            return Optional.ofNullable(object)
                    .map(e -> {
                        entityHelper.setId(e, documentSnapshot.getId());
                        return e;
                    });
        } catch (final Exception e) {
            throw new PersistenceException(e);
        }
    }
}
