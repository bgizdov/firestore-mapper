package io.github.bgizdov.firestore.mapper.it;

import static io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder.collection;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.cloud.Timestamp;
import com.google.cloud.firestore.WriteResult;
import io.github.bgizdov.firestore.mapper.exception.PersistenceException;
import io.github.bgizdov.firestore.mapper.it.entity.Employee;
import io.github.bgizdov.firestore.mapper.it.entity.Person;
import io.github.bgizdov.firestore.mapper.it.entity.Person_;
import io.github.bgizdov.firestore.mapper.metadata.RemoveAttribute;
import io.github.bgizdov.firestore.mapper.metadata.SetAttribute;
import io.github.bgizdov.firestore.mapper.metadata.UpdateAttribute;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ExecutionException;

class TransactionAndBatchIT extends EmulatorTestSupport {

    private static final List<String> TAGS = Arrays.asList("t");

    private Map<String, Object> e1Before;
    private Map<String, Object> e2Before;

    @BeforeEach
    void seed() {
        service.create(employee("e1", "p1", 5000));
        service.create(employee("e2", "p1", 900));
        e1Before = rawDocument("person/p1/employee/e1");
        e2Before = rawDocument("person/p1/employee/e2");
        // the pause makes the strict timestamp comparisons in the tests reliable
        pause();
    }

    private static void pause() {
        try {
            Thread.sleep(50);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    private Employee employee(final String id, final String personId, final Integer salary) {
        final Employee e = new Employee();
        e.setEmployeeId(id);
        e.setPersonId(personId);
        e.setSalary(salary);
        return e;
    }

    private Person person(final String id, final String name, final Integer age) {
        final Person p = new Person();
        p.setPersonId(id);
        p.setName(name);
        p.setAge(age);
        p.setTags(TAGS);
        return p;
    }

    private static Map<String, Object> expected(final Object... keysAndValues) {
        final Map<String, Object> map = new HashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            map.put((String) keysAndValues[i], keysAndValues[i + 1]);
        }
        return map;
    }

    private Map<String, Object> employeeDoc(final String id, final Object salary) {
        return expected("employeeId", id, "personId", "p1", "joiningDate", null,
            "salary", salary, "phoneNumbers", null);
    }

    private Map<String, Object> personDoc(final String id, final Object name, final Object age) {
        return expected("personId", id, "name", name, "age", age, "tags", TAGS);
    }

    /** Asserts the exact key set, exact non-timestamp values and that the timestamp keys are Timestamps. */
    private Map<String, Object> assertStored(final String path, final Map<String, Object> expected,
                                             final String... timestampKeys) {
        final Map<String, Object> raw = rawDocument(path);
        assertThat(raw).isNotNull();
        final Set<String> keys = new HashSet<>(expected.keySet());
        keys.addAll(Arrays.asList(timestampKeys));
        assertThat(raw).containsOnlyKeys(keys.toArray(new String[0]));
        for (final String key : timestampKeys) {
            assertThat(raw.get(key)).as(key).isInstanceOf(Timestamp.class);
        }
        final Map<String, Object> rest = new HashMap<>(raw);
        rest.keySet().removeAll(Arrays.asList(timestampKeys));
        assertThat(rest).isEqualTo(expected);
        return raw;
    }

    @Test
    void transactionReadsThenWrites() {
        final List<Employee> result = service.runTransaction(tx -> {
            final List<Employee> list = tx.get(collection(Person.class).withId("p1").subCollection(Employee.class));
            list.forEach(e -> {
                e.setSalary(6000);
                tx.set(e);
            });
            return list;
        });

        assertThat(result).hasSize(2);
        final Map<String, Object> e1 = assertStored("person/p1/employee/e1", employeeDoc("e1", 6000L), "modifiedDate");
        final Map<String, Object> e2 = assertStored("person/p1/employee/e2", employeeDoc("e2", 6000L), "modifiedDate");
        assertThat((Timestamp) e1.get("modifiedDate")).isGreaterThan((Timestamp) e1Before.get("modifiedDate"));
        assertThat((Timestamp) e2.get("modifiedDate")).isGreaterThan((Timestamp) e2Before.get("modifiedDate"));
    }

    @Test
    void transactionFindById() {
        final Optional<Employee> found = service.runTransaction(tx ->
            tx.findById(collection(Person.class).withId("p1").subCollection(Employee.class).withId("e1")));

        assertThat(found).isPresent();
        assertThat(found.get().getEmployeeId()).isEqualTo("e1");
        assertThat(found.get().getPersonId()).isEqualTo("p1");
        assertThat(found.get().getSalary()).isEqualTo(5000);
        assertThat(rawDocument("person/p1/employee/e1")).isEqualTo(e1Before);
        assertThat(rawDocument("person/p1/employee/e2")).isEqualTo(e2Before);
    }

    @Test
    void transactionRollsBackOnException() {
        assertThatThrownBy(() -> service.runTransaction(tx -> {
            final Employee e = employee("e1", "p1", 1);
            tx.set(e);
            tx.create(employee("e3", "p1", 3));
            throw new IllegalStateException("boom");
        })).isExactlyInstanceOf(PersistenceException.class)
            .hasMessageContaining("java.lang.IllegalStateException: boom")
            .hasCauseExactlyInstanceOf(ExecutionException.class)
            .cause().hasMessage("java.lang.IllegalStateException: boom")
            .hasCauseExactlyInstanceOf(IllegalStateException.class)
            .rootCause().isExactlyInstanceOf(IllegalStateException.class).hasMessage("boom");

        assertThat(rawDocument("person/p1/employee/e1")).isEqualTo(e1Before);
        assertThat(rawDocument("person/p1/employee/e2")).isEqualTo(e2Before);
        assertThat(rawDocument("person/p1/employee/e3")).isNull();
    }

    @Test
    void batchCommitsAllWrites() {
        service.create(person("p1", "Ada", 30));
        service.create(person("p3", "Cy", 52));

        final List<WriteResult> results = service.writeInBatch(b -> {
            b.set(person("p1", "Grace", 31));
            b.create(person("p2", "Bob", 25));
            b.delete(person("p3", null, null));
            b.update("person/p1", "age", 1);
        });

        assertThat(results).hasSize(4);
        // the batch set merges and stamps only the update time: the stored create time is kept
        assertStored("person/p1", personDoc("p1", "Grace", 1L), "created", "lastModified");
        assertStored("person/p2", personDoc("p2", "Bob", 25L), "created", "lastModified");
        assertThat(rawDocument("person/p3")).isNull();
    }

    private static final String[] PERSON_TIMES = {"created", "lastModified"};

    private Map<String, Object> createPerson() {
        service.create(person("p1", "Ada", 30));
        final Map<String, Object> before = rawDocument("person/p1");
        pause();
        return before;
    }

    private static Timestamp time(final Map<String, Object> raw, final String key) {
        return (Timestamp) raw.get(key);
    }

    private static SetAttribute<Person> setNameAndAge() {
        return SetAttribute.<Person, String, String>withKeys(Person_.personId, "p1")
            .set(Person_.name, "Grace")
            .set(Person_.age, 50);
    }

    private static RemoveAttribute<Person> removeAge() {
        return RemoveAttribute.<Person, String, String>withKeys(Person_.personId, "p1")
            .remove(Person_.age);
    }

    private static UpdateAttribute<Person> updateNameAndAge() {
        return UpdateAttribute.<Person, String, String>withKeys(Person_.personId, "p1")
            .update(Person_.name, "Grace")
            .update(Person_.age, 51);
    }

    private void assertAttributeSet(final Map<String, Object> before) {
        final Map<String, Object> raw = assertStored("person/p1", personDoc("p1", "Grace", 50L), PERSON_TIMES);
        // batch/transaction SetAttribute: created untouched, lastModified stamped with a new Date
        assertThat(time(raw, "created")).isEqualTo(time(before, "created"));
        assertThat(time(raw, "lastModified")).isGreaterThan(time(before, "lastModified"));
    }

    private void assertAttributeRemoved(final Map<String, Object> before) {
        final Map<String, Object> expected = personDoc("p1", "Ada", null);
        expected.remove("age");
        final Map<String, Object> raw = assertStored("person/p1", expected, PERSON_TIMES);
        assertThat(raw).doesNotContainKey("age");
        // batch/transaction RemoveAttribute: neither timestamp is touched
        assertThat(time(raw, "created")).isEqualTo(time(before, "created"));
        assertThat(time(raw, "lastModified")).isEqualTo(time(before, "lastModified"));
    }

    private void assertAttributeUpdated(final Map<String, Object> before) {
        final Map<String, Object> raw = assertStored("person/p1", personDoc("p1", "Grace", 51L), PERSON_TIMES);
        // batch/transaction UpdateAttribute: created untouched, lastModified stamped with a new Date
        assertThat(time(raw, "created")).isEqualTo(time(before, "created"));
        assertThat(time(raw, "lastModified")).isGreaterThan(time(before, "lastModified"));
    }

    private void addUnmappedKey() {
        try {
            firestore.document("person/p1").update("extra", "keep").get();
        } catch (final Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void batchSetMergesAndKeepsUnmappedKeysAndTheCreateTime() {
        final Map<String, Object> before = createPerson();
        addUnmappedKey();

        service.writeInBatch(b -> b.set(person("p1", "Grace", null)));

        final Map<String, Object> expected = personDoc("p1", "Grace", null);
        expected.put("extra", "keep");
        final Map<String, Object> raw = assertStored("person/p1", expected, PERSON_TIMES);
        assertThat(time(raw, "created")).isEqualTo(time(before, "created"));
        assertThat(time(raw, "lastModified")).isGreaterThan(time(before, "lastModified"));
    }

    @Test
    void batchSetOnAnAbsentDocumentLeavesTheCreateTimeOut() {
        service.writeInBatch(b -> b.set(person("p9", "Zed", 1)));

        assertStored("person/p9", personDoc("p9", "Zed", 1L), "lastModified");
    }

    @Test
    void batchSetWritesTheCreateTimeTheEntityCarries() {
        final Person person = person("p9", "Zed", 1);
        final java.util.Date created = new java.util.Date(1_000_000L);
        person.setCreated(created);

        service.writeInBatch(b -> b.set(person));

        final Map<String, Object> raw = assertStored("person/p9", personDoc("p9", "Zed", 1L), PERSON_TIMES);
        assertThat(raw.get("created")).isEqualTo(Timestamp.of(created));
    }

    @Test
    void batchSetOverwriteReplacesTheDocument() {
        createPerson();
        addUnmappedKey();

        service.writeInBatch(b -> b.setOverwrite(person("p1", "Grace", null)));

        final Map<String, Object> raw = assertStored("person/p1", personDoc("p1", "Grace", null), PERSON_TIMES);
        assertThat(raw).doesNotContainKey("extra");
        assertThat(time(raw, "created")).isEqualTo(time(raw, "lastModified"));
    }

    @Test
    void batchCreateStampsBothTimesWithOneDate() {
        service.writeInBatch(b -> b.create(person("p2", "Bob", 25)));

        final Map<String, Object> raw = assertStored("person/p2", personDoc("p2", "Bob", 25L), PERSON_TIMES);
        assertThat(time(raw, "created")).isEqualTo(time(raw, "lastModified"));
    }

    @Test
    void batchCreateStoresAGeneratedId() {
        final Person[] created = new Person[1];

        service.writeInBatch(b -> created[0] = b.create(person(null, "Bob", 25)));

        assertThat(created[0].getPersonId()).isNotBlank();
        assertStored("person/" + created[0].getPersonId(),
            personDoc(created[0].getPersonId(), "Bob", 25L), PERSON_TIMES);
    }

    @Test
    void transactionSetMergesAndKeepsUnmappedKeysAndTheCreateTime() {
        final Map<String, Object> before = createPerson();
        addUnmappedKey();

        service.runTransaction(tx -> {
            tx.set(person("p1", "Grace", null));
            return null;
        });

        final Map<String, Object> expected = personDoc("p1", "Grace", null);
        expected.put("extra", "keep");
        final Map<String, Object> raw = assertStored("person/p1", expected, PERSON_TIMES);
        assertThat(time(raw, "created")).isEqualTo(time(before, "created"));
    }

    @Test
    void transactionSetOverwriteReplacesTheDocument() {
        createPerson();
        addUnmappedKey();

        service.runTransaction(tx -> {
            tx.setOverwrite(person("p1", "Grace", null));
            return null;
        });

        final Map<String, Object> raw = assertStored("person/p1", personDoc("p1", "Grace", null), PERSON_TIMES);
        assertThat(raw).doesNotContainKey("extra");
    }

    @Test
    void transactionCreateStoresAGeneratedId() {
        final Person created = service.runTransaction(tx -> tx.create(person(null, "Bob", 25)));

        assertStored("person/" + created.getPersonId(), personDoc(created.getPersonId(), "Bob", 25L), PERSON_TIMES);
    }

    @Test
    void batchSetAttribute() {
        final Map<String, Object> before = createPerson();

        final List<WriteResult> results = service.writeInBatch(b -> b.set(setNameAndAge()));

        assertThat(results).hasSize(1);
        assertAttributeSet(before);
    }

    @Test
    void batchRemoveAttribute() {
        final Map<String, Object> before = createPerson();

        final List<WriteResult> results = service.writeInBatch(b -> b.remove(removeAge()));

        assertThat(results).hasSize(1);
        assertAttributeRemoved(before);
    }

    @Test
    void batchUpdateAttribute() {
        final Map<String, Object> before = createPerson();

        final List<WriteResult> results = service.writeInBatch(b -> b.update(updateNameAndAge()));

        assertThat(results).hasSize(1);
        assertAttributeUpdated(before);
    }

    @Test
    void transactionSetAttribute() {
        final Map<String, Object> before = createPerson();

        service.runTransaction(tx -> {
            tx.set(setNameAndAge());
            return null;
        });

        assertAttributeSet(before);
    }

    @Test
    void transactionRemoveAttribute() {
        final Map<String, Object> before = createPerson();

        service.runTransaction(tx -> {
            tx.remove(removeAge());
            return null;
        });

        assertAttributeRemoved(before);
    }

    @Test
    void transactionUpdateAttribute() {
        final Map<String, Object> before = createPerson();

        service.runTransaction(tx -> {
            tx.update(updateNameAndAge());
            return null;
        });

        assertAttributeUpdated(before);
    }
}
