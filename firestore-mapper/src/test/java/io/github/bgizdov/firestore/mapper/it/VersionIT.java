package io.github.bgizdov.firestore.mapper.it;

import static io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder.collection;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.api.gax.rpc.ApiException;
import com.google.api.gax.rpc.StatusCode;
import com.google.cloud.Timestamp;
import com.google.cloud.firestore.WriteResult;
import io.github.bgizdov.firestore.mapper.entity.CreateTime;
import io.github.bgizdov.firestore.mapper.entity.Entity;
import io.github.bgizdov.firestore.mapper.entity.Id;
import io.github.bgizdov.firestore.mapper.entity.UpdateTime;
import io.github.bgizdov.firestore.mapper.entity.Version;
import io.github.bgizdov.firestore.mapper.exception.OptimisticLockException;
import io.github.bgizdov.firestore.mapper.exception.PersistenceException;
import io.github.bgizdov.firestore.mapper.it.entity.Account;
import io.github.bgizdov.firestore.mapper.it.entity.Account_;
import io.github.bgizdov.firestore.mapper.it.entity.Person;
import io.github.bgizdov.firestore.mapper.it.entity.Person_;
import io.github.bgizdov.firestore.mapper.PersistenceService;
import io.github.bgizdov.firestore.mapper.metadata.UpdateAttribute;
import io.github.bgizdov.firestore.mapper.provider.firestore.PersistenceConfig;
import io.github.bgizdov.firestore.mapper.provider.firestore.PersistenceServiceFactory;
import io.github.bgizdov.firestore.mapper.util.PropertyNamingStrategies;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import lombok.Data;
import org.junit.jupiter.api.Test;

/**
 * Optimistic locking with {@code @Version} in the service, batches and transactions. The emulator answers both a stale update
 * time and an update of a deleted document with FAILED_PRECONDITION (not NOT_FOUND); both are pinned.
 */
class VersionIT extends EmulatorTestSupport {

    private static final String PATH = "account/a1";

    @Data
    @Entity("versioned_settings")
    public static class Settings {
        @Id
        private String id;
        private Map<String, Object> options;
        @Version
        private Timestamp version;
    }

    @Data
    @Entity("dotted_account")
    public static class DottedAccount {
        @Id
        private String id;
        private String ownerName;
        @Version
        private Instant version;
    }

    @Data
    @Entity("dated_account")
    public static class DatedAccount {
        @Id
        private String id;
        private String owner;
        @CreateTime
        private java.util.Date created;
        @UpdateTime
        private java.util.Date updated;
        @Version
        private Instant version;
    }

    private static Account account(final String owner, final long balance) {
        final Account account = new Account();
        account.setId("a1");
        account.setOwner(owner);
        account.setBalance(balance);
        return account;
    }

    private Account read() {
        return service.findById(collection(Account.class).withId("a1")).orElseThrow();
    }

    private Timestamp storedUpdateTime(final String path) throws Exception {
        return firestore.document(path).get().get().getUpdateTime();
    }

    private static Instant instant(final Timestamp t) {
        return Instant.ofEpochSecond(t.getSeconds(), t.getNanos());
    }

    private static StatusCode.Code status(final Throwable t) {
        for (Throwable c = t; c != null; c = c.getCause()) {
            if (c instanceof ApiException) {
                return ((ApiException) c).getStatusCode().getCode();
            }
        }
        return null;
    }

    @Test
    void createSetsVersion() throws Exception {
        final Account account = service.create(account("ann", 10));

        assertThat(account.getVersion()).isNotNull();
        assertThat(account.getVersion()).isEqualTo(instant(storedUpdateTime(PATH)));
        assertThat(rawDocument(PATH)).doesNotContainKey("version");
    }

    @Test
    void findSetsVersion() throws Exception {
        service.create(account("ann", 10));

        assertThat(read().getVersion()).isEqualTo(instant(storedUpdateTime(PATH)));
        assertThat(service.find(collection(Account.class)).get(0).getVersion())
            .isEqualTo(instant(storedUpdateTime(PATH)));
    }

    @Test
    void setWithCurrentVersionSucceedsAndRefreshesVersion() throws Exception {
        service.create(account("ann", 10));
        final Account copy = read();
        final Instant before = copy.getVersion();
        copy.setBalance(20L);

        final List<WriteResult> results = service.set(copy);

        assertThat(results).hasSize(1);
        assertThat(copy.getVersion()).isAfter(before)
            .isEqualTo(instant(results.get(0).getUpdateTime()))
            .isEqualTo(instant(storedUpdateTime(PATH)));
        assertThat(rawDocument(PATH)).containsEntry("balance", 20L).containsEntry("owner", "ann")
            .doesNotContainKey("version");
        // the refreshed version allows a second write
        copy.setBalance(30L);
        service.set(copy);
        assertThat(rawDocument(PATH)).containsEntry("balance", 30L);
    }

    @Test
    void staleSetThrowsOptimisticLock() {
        service.create(account("ann", 10));
        final Account first = read();
        final Account second = read();
        first.setBalance(20L);
        service.set(first);
        second.setBalance(99L);

        assertThatThrownBy(() -> service.set(second))
            .isInstanceOf(OptimisticLockException.class)
            .hasMessageContaining(PATH)
            .satisfies(e -> assertThat(status(e)).isEqualTo(StatusCode.Code.FAILED_PRECONDITION));
        assertThat(rawDocument(PATH)).containsEntry("balance", 20L);
    }

    @Test
    void setAfterDeleteThrowsOptimisticLock() throws Exception {
        service.create(account("ann", 10));
        final Account copy = read();
        firestore.document(PATH).delete().get();

        assertThatThrownBy(() -> service.set(copy))
            .isInstanceOf(OptimisticLockException.class)
            .hasMessageContaining(PATH)
            // the emulator reports a deleted document under an update-time precondition as FAILED_PRECONDITION
            .satisfies(e -> assertThat(status(e)).isEqualTo(StatusCode.Code.FAILED_PRECONDITION));
        assertThat(rawDocument(PATH)).isNull();
    }

    @Test
    void staleSetAttributeThrows() {
        service.create(account("ann", 10));
        final Account first = read();
        final Account second = read();
        first.setOwner("bob");
        service.set(first, Account_.owner);
        second.setBalance(99L);

        assertThatThrownBy(() -> service.set(second, Account_.balance))
            .isInstanceOf(OptimisticLockException.class)
            .satisfies(e -> assertThat(status(e)).isEqualTo(StatusCode.Code.FAILED_PRECONDITION));
        assertThat(rawDocument(PATH)).containsEntry("balance", 10L).containsEntry("owner", "bob");
    }

    @Test
    void setAttributeWritesOnlyThatFieldAndRefreshesVersion() throws Exception {
        service.create(account("ann", 10));
        final Account copy = read();
        copy.setOwner("bob");
        copy.setBalance(99L);

        final WriteResult result = service.set(copy, Account_.owner);

        assertThat(rawDocument(PATH)).containsEntry("owner", "bob").containsEntry("balance", 10L);
        assertThat(copy.getVersion()).isEqualTo(instant(result.getUpdateTime()))
            .isEqualTo(instant(storedUpdateTime(PATH)));
    }

    @Test
    void staleDeleteThrows() {
        service.create(account("ann", 10));
        final Account first = read();
        final Account second = read();
        first.setBalance(20L);
        service.set(first);

        assertThatThrownBy(() -> service.delete(second))
            .isInstanceOf(OptimisticLockException.class)
            .hasMessageContaining(PATH)
            .satisfies(e -> assertThat(status(e)).isEqualTo(StatusCode.Code.FAILED_PRECONDITION));
        assertThat(rawDocument(PATH)).isNotNull();

        service.delete(first);
        assertThat(rawDocument(PATH)).isNull();
    }

    @Test
    void nullVersionSetThrowsIllegalState() {
        service.create(account("ann", 10));
        final Account noVersion = account("bob", 1);

        assertThatThrownBy(() -> service.set(noVersion))
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("Account account/a1 has no version: read it first, or use create");
        assertThatThrownBy(() -> service.set(noVersion, Account_.owner))
            .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> service.delete(noVersion))
            .isInstanceOf(IllegalStateException.class);
        assertThat(rawDocument(PATH)).containsEntry("owner", "ann");
    }

    @Test
    void setOverwriteUnsupported() {
        final Account account = service.create(account("ann", 10));

        assertThatThrownBy(() -> service.setOverwrite(account))
            .isInstanceOf(UnsupportedOperationException.class)
            .hasMessage("setOverwrite cannot check @Version; use set");
    }

    @Test
    void batchSetOverwriteUnsupported() {
        final Account account = service.create(account("ann", 10));

        assertThatThrownBy(() -> service.writeInBatch(batch -> batch.setOverwrite(account)))
            .isInstanceOf(UnsupportedOperationException.class)
            .hasMessage("setOverwrite cannot check @Version; use set");
        assertThatThrownBy(() -> service.runTransaction(tx -> {
            tx.setOverwrite(account);
            return null;
        })).isInstanceOf(UnsupportedOperationException.class);
    }

    private DatedAccount createDated() {
        final DatedAccount dated = new DatedAccount();
        dated.setId("d1");
        dated.setOwner("ann");
        return service.create(dated);
    }

    private DatedAccount readDated() {
        return service.findById(collection(DatedAccount.class).withId("d1")).orElseThrow();
    }

    @Test
    void setKeepsTheStoredCreateTimeWhenTheEntityHasNone() {
        createDated();
        final Object created = rawDocument("dated_account/d1").get("created");
        final DatedAccount copy = readDated();
        copy.setCreated(null);
        copy.setOwner("bob");

        service.set(copy);

        final Map<String, Object> raw = rawDocument("dated_account/d1");
        assertThat(raw).containsEntry("owner", "bob").containsEntry("created", created);
        assertThat(copy.getCreated()).isNull();
    }

    @Test
    void batchAndTransactionSetKeepTheStoredCreateTimeWhenTheEntityHasNone() {
        createDated();
        final Object created = rawDocument("dated_account/d1").get("created");
        final DatedAccount viaBatch = readDated();
        viaBatch.setCreated(null);
        viaBatch.setOwner("bob");

        service.writeInBatch(batch -> batch.set(viaBatch));

        assertThat(rawDocument("dated_account/d1")).containsEntry("owner", "bob").containsEntry("created", created);
        final DatedAccount viaTransaction = readDated();
        viaTransaction.setCreated(null);
        viaTransaction.setOwner("cy");

        service.runTransaction(tx -> {
            tx.set(viaTransaction);
            return null;
        });

        assertThat(rawDocument("dated_account/d1")).containsEntry("owner", "cy").containsEntry("created", created);
    }

    @Test
    void setReplacesNestedMapAtTopLevel() {
        final Settings settings = new Settings();
        settings.setId("s1");
        settings.setOptions(new HashMap<>(Map.of("a", 1L, "b", 2L)));
        service.create(settings);

        settings.setOptions(new HashMap<>(Map.of("c", 3L)));
        service.set(settings);

        // update replaces the whole top-level field: no deep merge of "a" and "b" as merge-set would do
        assertThat(rawDocument("versioned_settings/s1")).containsEntry("options", Map.of("c", 3L));
    }

    @Test
    void setWritesNullFieldsAsExplicitNulls() {
        service.create(account("ann", 10));
        final Account copy = read();
        copy.setOwner(null);

        service.set(copy);

        assertThat(rawDocument(PATH)).containsKey("owner").containsEntry("owner", null);
    }

    @Test
    void unversionedEntityUnchanged() throws Exception {
        final Person person = new Person();
        person.setPersonId("p1");
        person.setName("ann");
        service.create(person);
        firestore.document("person/p1").update("extra", "kept").get();

        final Person stale = new Person();
        stale.setPersonId("p1");
        stale.setAge(3);
        service.set(stale);

        // merge-set without a precondition: no version needed, unrelated fields kept
        assertThat(rawDocument("person/p1")).containsEntry("age", 3L).containsEntry("extra", "kept");

        final Person missing = new Person();
        missing.setPersonId("p2");
        missing.setName("new");
        service.set(missing);
        assertThat(rawDocument("person/p2")).containsEntry("name", "new");

        service.setOverwrite(missing);
        service.delete(missing);
        assertThat(rawDocument("person/p2")).isNull();
    }

    @Test
    void setVersionAttributeRejected() {
        service.create(account("ann", 10));
        final Account copy = read();

        assertThatThrownBy(() -> service.set(copy, Account_.version))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("version is not a stored property of Account");
        assertThat(rawDocument(PATH)).doesNotContainKey("version");
    }

    @Test
    void mixedSetRefreshesVersionAndAppliesPlainWrite() throws Exception {
        service.create(account("ann", 10));
        final Account copy = read();
        copy.setBalance(20L);
        final Person person = new Person();
        person.setPersonId("p1");
        person.setName("ann");

        final List<WriteResult> results = service.set(copy, person);

        assertThat(results).hasSize(2);
        assertThat(copy.getVersion()).isEqualTo(instant(results.get(0).getUpdateTime()))
            .isEqualTo(instant(storedUpdateTime(PATH)));
        assertThat(rawDocument(PATH)).containsEntry("balance", 20L);
        assertThat(rawDocument("person/p1")).containsEntry("name", "ann");
    }

    @Test
    void staleMixedSetNamesOnlyVersionedPath() {
        service.create(account("ann", 10));
        final Account first = read();
        final Account second = read();
        service.set(first);
        final Person person = new Person();
        person.setPersonId("p1");
        person.setName("ann");

        assertThatThrownBy(() -> service.set(second, person))
            .isInstanceOf(OptimisticLockException.class)
            .hasMessage("Document(s) account/a1 changed or deleted since read");
        assertThat(rawDocument("person/p1")).isNull();
    }

    @Test
    void dottedStoredKeyIsOneTopLevelField() {
        final PersistenceService dotted = PersistenceServiceFactory.create(
            firestore, PersistenceConfig.builder().namingStrategy(PropertyNamingStrategies.LOWER_DOT_CASE).build());
        final DottedAccount account = new DottedAccount();
        account.setId("d1");
        account.setOwnerName("ann");
        dotted.create(account);
        account.setOwnerName("bob");

        dotted.set(account);

        final Map<String, Object> raw = rawDocument("dotted_account/d1");
        assertThat(raw).containsEntry("owner.name", "bob").doesNotContainKey("owner");
    }

    @Test
    void plainUpdateOnMissingDocStillPersistenceException() {
        assertThatThrownBy(() -> service.update(
                UpdateAttribute.<Person, String, String>withKeys(Person_.personId, "missing")
                    .update(Person_.name, "x")))
            .isInstanceOf(PersistenceException.class)
            .isNotInstanceOf(OptimisticLockException.class);
    }

    @Test
    void batchSetWithCurrentVersionRefreshesVersion() throws Exception {
        service.create(account("ann", 10));
        final Account copy = read();
        final Instant before = copy.getVersion();
        copy.setBalance(20L);
        final Person person = new Person();
        person.setPersonId("p1");
        person.setName("ann");

        final List<WriteResult> results = service.writeInBatch(batch -> {
            batch.set(person);
            batch.set(copy);
        });

        assertThat(results).hasSize(2);
        assertThat(copy.getVersion()).isAfter(before)
            .isEqualTo(instant(results.get(1).getUpdateTime()))
            .isEqualTo(instant(storedUpdateTime(PATH)));
        assertThat(rawDocument(PATH)).containsEntry("balance", 20L).doesNotContainKey("version");
        assertThat(rawDocument("person/p1")).containsEntry("name", "ann");
    }

    @Test
    void batchStaleSetThrowsOptimisticLock() {
        service.create(account("ann", 10));
        final Account first = read();
        final Account second = read();
        first.setBalance(20L);
        service.set(first);
        second.setBalance(99L);
        final Instant staleVersion = second.getVersion();
        final Person person = new Person();
        person.setPersonId("p1");
        person.setName("ann");

        assertThatThrownBy(() -> service.writeInBatch(batch -> {
            batch.set(person);
            batch.set(second);
        }))
            .isInstanceOf(OptimisticLockException.class)
            .hasMessage("Document(s) account/a1 changed or deleted since read")
            .satisfies(e -> assertThat(status(e)).isEqualTo(StatusCode.Code.FAILED_PRECONDITION));
        assertThat(rawDocument(PATH)).containsEntry("balance", 20L);
        assertThat(rawDocument("person/p1")).isNull();
        assertThat(second.getVersion()).isEqualTo(staleVersion);
    }

    @Test
    void batchStaleDeleteThrows() {
        service.create(account("ann", 10));
        final Account first = read();
        final Account second = read();
        service.set(first);

        assertThatThrownBy(() -> service.writeInBatch(batch -> batch.delete(second)))
            .isInstanceOf(OptimisticLockException.class)
            .hasMessageContaining(PATH)
            .satisfies(e -> assertThat(status(e)).isEqualTo(StatusCode.Code.FAILED_PRECONDITION));
        assertThat(rawDocument(PATH)).isNotNull();

        service.writeInBatch(batch -> batch.delete(first));
        assertThat(rawDocument(PATH)).isNull();
    }

    @Test
    void batchCreateSetsVersion() throws Exception {
        final Account account = account("ann", 10);
        final Person person = new Person();
        person.setPersonId("p1");
        person.setName("ann");

        final List<WriteResult> results = service.writeInBatch(batch -> {
            batch.create(person);
            batch.create(account);
        });

        assertThat(account.getVersion()).isEqualTo(instant(results.get(1).getUpdateTime()))
            .isEqualTo(instant(storedUpdateTime(PATH)));
        assertThat(rawDocument(PATH)).doesNotContainKey("version");
        // the version allows a versioned set straight after
        account.setBalance(20L);
        service.set(account);
        assertThat(rawDocument(PATH)).containsEntry("balance", 20L);
    }

    @Test
    void batchNullVersionThrowsIllegalStateAndWritesNothing() {
        service.create(account("ann", 10));
        final Account noVersion = account("bob", 1);
        final Person person = new Person();
        person.setPersonId("p1");
        person.setName("ann");

        assertThatThrownBy(() -> service.writeInBatch(batch -> {
            batch.set(person);
            batch.set(noVersion);
        }))
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("Account account/a1 has no version: read it first, or use create");
        assertThatThrownBy(() -> service.writeInBatch(batch -> batch.delete(noVersion)))
            .isInstanceOf(IllegalStateException.class);
        assertThat(rawDocument(PATH)).containsEntry("owner", "ann");
        assertThat(rawDocument("person/p1")).isNull();
    }

    @Test
    void transactionStaleSetThrowsOptimisticLock() {
        service.create(account("ann", 10));
        final Account first = read();
        final Account second = read();
        first.setBalance(20L);
        service.set(first);
        second.setBalance(99L);

        assertThatThrownBy(() -> service.runTransaction(transaction -> {
            transaction.set(second);
            return null;
        }))
            .isInstanceOf(OptimisticLockException.class)
            .hasMessage("Document(s) account/a1 changed or deleted since read")
            .satisfies(e -> assertThat(status(e)).isEqualTo(StatusCode.Code.FAILED_PRECONDITION));
        assertThat(rawDocument(PATH)).containsEntry("balance", 20L);
    }

    @Test
    void transactionReadThenSetSucceeds() throws Exception {
        service.create(account("ann", 10));
        final Instant stored = instant(storedUpdateTime(PATH));

        final Account written = service.runTransaction(transaction -> {
            final Account account = transaction.findById(collection(Account.class).withId("a1")).orElseThrow();
            account.setBalance(account.getBalance() + 5);
            transaction.set(account);
            return account;
        });

        assertThat(rawDocument(PATH)).containsEntry("balance", 15L).doesNotContainKey("version");
        // inside a transaction the version is not refreshed: it stays the one read
        assertThat(written.getVersion()).isEqualTo(stored);
        assertThat(read().getVersion()).isAfter(stored);
    }

    @Test
    void transactionDeleteWithCurrentVersionSucceeds() {
        service.create(account("ann", 10));
        final Account copy = read();

        service.runTransaction(transaction -> {
            transaction.delete(copy);
            return null;
        });

        assertThat(rawDocument(PATH)).isNull();
    }

    @Test
    void transactionConflictIsNotRetried() {
        service.create(account("ann", 10));
        final Account first = read();
        final Account second = read();
        service.set(first);
        final AtomicInteger invocations = new AtomicInteger();

        assertThatThrownBy(() -> service.runTransaction(transaction -> {
            invocations.incrementAndGet();
            transaction.delete(second);
            return null;
        }))
            .isInstanceOf(OptimisticLockException.class)
            .hasMessageContaining(PATH);
        assertThat(invocations).hasValue(1);
        assertThat(rawDocument(PATH)).isNotNull();
    }

    @Test
    void optimisticLockFromTransactionFunctionRethrownAsIs() {
        final OptimisticLockException thrown = new OptimisticLockException("mine", null);

        assertThatThrownBy(() -> service.runTransaction(transaction -> {
            throw thrown;
        })).isSameAs(thrown);
    }

    @Test
    void transactionNullVersionThrowsIllegalState() {
        service.create(account("ann", 10));
        final Account noVersion = account("bob", 1);

        assertThatThrownBy(() -> service.runTransaction(transaction -> {
            transaction.set(noVersion);
            return null;
        }))
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("Account account/a1 has no version: read it first, or use create");
        assertThat(rawDocument(PATH)).containsEntry("owner", "ann");
    }

    @Test
    void batchPlainUpdateOnMissingDocStillPersistenceException() {
        assertThatThrownBy(() -> service.writeInBatch(batch -> batch.update(
                UpdateAttribute.<Person, String, String>withKeys(Person_.personId, "missing")
                    .update(Person_.name, "x"))))
            .isInstanceOf(PersistenceException.class)
            .isNotInstanceOf(OptimisticLockException.class);
    }

    @Test
    void transactionPlainUpdateOnMissingDocStillPersistenceException() {
        assertThatThrownBy(() -> service.runTransaction(transaction -> {
            transaction.update(UpdateAttribute.<Person, String, String>withKeys(Person_.personId, "missing")
                .update(Person_.name, "x"));
            return null;
        }))
            .isInstanceOf(PersistenceException.class)
            .isNotInstanceOf(OptimisticLockException.class);
    }

    @Test
    void userExceptionInTransactionStillWrapped() {
        final IllegalStateException mine = new IllegalStateException("mine");

        assertThatThrownBy(() -> service.runTransaction(transaction -> {
            throw mine;
        }))
            .isInstanceOf(PersistenceException.class)
            .isNotInstanceOf(OptimisticLockException.class)
            .hasRootCause(mine);
        assertThatThrownBy(() -> service.writeInBatch(batch -> {
            throw mine;
        }))
            .isInstanceOf(PersistenceException.class)
            .hasRootCause(mine);
    }
}
