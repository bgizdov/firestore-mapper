package io.github.bgizdov.firestore.mapper.provider.firestore.query;

import static io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder.collection;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.bgizdov.firestore.mapper.it.entity.Account;
import io.github.bgizdov.firestore.mapper.it.entity.Account_;
import io.github.bgizdov.firestore.mapper.metadata.MetadataProcessor;
import java.time.Instant;
import java.util.List;
import java.util.function.Consumer;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The @Version attribute is never stored, so a filter or ordering on it would silently match nothing. */
class VersionAttributeQueryTest {

    private static final String MESSAGE = "version is the @Version of Account and is not stored";

    @BeforeAll
    static void initMetadata() {
        MetadataProcessor.init("io.github.bgizdov.firestore.mapper.it.entity");
    }

    @Test
    void versionAttributeRejectedInFiltersAndOrderings() {
        final Instant now = Instant.now();
        final List<Consumer<QueryBuilder<Account>>> calls = List.of(
            q -> q.whereEqualTo(Account_.version, now),
            q -> q.whereNotEqualTo(Account_.version, now),
            q -> q.whereGreaterThan(Account_.version, now),
            q -> q.whereGreaterThanOrEqualTo(Account_.version, now),
            q -> q.whereLessThan(Account_.version, now),
            q -> q.whereLessThanOrEqualTo(Account_.version, now),
            q -> q.whereArrayContains(Account_.version, now),
            q -> q.whereArrayContainsAny(Account_.version, List.of(now)),
            q -> q.whereIn(Account_.version, List.of(now)),
            q -> q.whereNotIn(Account_.version, List.of(now)),
            q -> q.orderBy(Account_.version),
            q -> q.orderByDesc(Account_.version));
        for (final Consumer<QueryBuilder<Account>> call : calls) {
            final ThrowingCallable callable = () -> call.accept(collection(Account.class));
            assertThatThrownBy(callable)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(MESSAGE);
        }
    }

    @Test
    void otherAttributesStillAccepted() {
        collection(Account.class).whereEqualTo(Account_.owner, "ann").orderBy(Account_.balance);
    }
}
