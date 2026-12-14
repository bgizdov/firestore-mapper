package io.github.bgizdov.firestore.mapper.it;

import static io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder.collection;
import static io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder.collectionGroup;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.cloud.Timestamp;
import com.google.cloud.firestore.Firestore;
import io.github.bgizdov.firestore.mapper.PersistenceService;
import io.github.bgizdov.firestore.mapper.exception.PersistenceException;
import io.github.bgizdov.firestore.mapper.it.entity.LiteralParentEmployee;
import io.github.bgizdov.firestore.mapper.it.entity.PrefixedEmployee;
import io.github.bgizdov.firestore.mapper.it.entity.Product;
import io.github.bgizdov.firestore.mapper.it.entity.Product_;
import io.github.bgizdov.firestore.mapper.it.entity.PrefixedPerson;
import io.github.bgizdov.firestore.mapper.it.entity.PrefixedEmployee_;
import io.github.bgizdov.firestore.mapper.it.entity.PrefixedPerson_;
import io.github.bgizdov.firestore.mapper.it.entity.PrefixedTimesheet;
import io.github.bgizdov.firestore.mapper.it.entity.PrefixedTimesheet_;
import io.github.bgizdov.firestore.mapper.it.entity.SnakeAudit;
import io.github.bgizdov.firestore.mapper.it.entity.SnakeAudit_;
import io.github.bgizdov.firestore.mapper.metadata.AttributeValue;
import io.github.bgizdov.firestore.mapper.metadata.RemoveAttribute;
import io.github.bgizdov.firestore.mapper.metadata.SetAttribute;
import io.github.bgizdov.firestore.mapper.metadata.UpdateAttribute;
import io.github.bgizdov.firestore.mapper.provider.firestore.PersistenceConfig;
import io.github.bgizdov.firestore.mapper.provider.firestore.PersistenceServiceFactory;
import io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder;
import io.github.bgizdov.firestore.mapper.util.PropertyNamingStrategies;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Characterises naming strategies and the collection-name prefix. Tests whose name starts with
 * "collectionPrefix" use the prefix "fu_" with SNAKE_CASE; the others use SNAKE_CASE alone.
 */
class NamingAndPrefixIT extends EmulatorTestSupport {

    @Override
    protected PersistenceService createService(final Firestore firestore) {
        return PersistenceServiceFactory.create(firestore, PersistenceConfig.builder().namingStrategy(PropertyNamingStrategies.SNAKE_CASE).build());
    }

    @BeforeEach
    void useSnakeCaseWithPrefixForPrefixTests(final TestInfo info) {
        if (info.getTestMethod().get().getName().startsWith("collectionPrefix")) {
            service = PersistenceServiceFactory.create(firestore,
                PersistenceConfig.builder().collectionPrefix("fu_").namingStrategy(PropertyNamingStrategies.SNAKE_CASE).build());
        }
    }

    private SnakeAudit audit(final String id, final String displayName) {
        final SnakeAudit a = new SnakeAudit();
        a.setId(id);
        a.setDisplayName(displayName);
        return a;
    }

    private static Map<String, Object> expected(final Object... keysAndValues) {
        final Map<String, Object> map = new HashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            map.put((String) keysAndValues[i], keysAndValues[i + 1]);
        }
        return map;
    }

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
    void snakeCaseFieldNames() {
        service.create(audit("a1", "x"));

        assertStored("audit/a1", expected("id", "a1", "display_name", "x", "amount", null),
            "created_at", "updated_at");
        assertThat(rawDocument("audit/a1")).doesNotContainKey("displayName");
    }

    @Test
    void snakeCaseQueryByAttribute() {
        service.create(audit("a1", "x"));
        service.create(audit("a2", "other"));

        final List<SnakeAudit> found = service.find(collection(SnakeAudit.class).whereEqualTo(SnakeAudit_.displayName, "x"));

        assertThat(found).hasSize(1);
        assertThat(found.get(0).getId()).isEqualTo("a1");
        assertThat(found.get(0).getDisplayName()).isEqualTo("x");
    }

    @Test
    void updateFieldsTranslatesNames() {
        service.create(audit("a1", "x"));
        final Map<String, Object> before = rawDocument("audit/a1");
        final Map<String, Object> fields = new HashMap<>();
        fields.put("displayName", "y");

        service.updateFields("audit/a1", fields);

        final Map<String, Object> raw = assertStored("audit/a1",
            expected("id", "a1", "display_name", "y", "amount", null), "created_at", "updated_at");
        assertThat(raw.get("created_at")).isEqualTo(before.get("created_at"));
        assertThat(raw.get("updated_at")).isEqualTo(before.get("updated_at"));
    }

    @Test
    void collectionPrefixOnTopLevel() {
        service.create(audit("a1", "x"));

        assertStored("fu_audit/a1", expected("id", "a1", "display_name", "x", "amount", null),
            "created_at", "updated_at");
        assertThat(rawDocument("audit/a1")).isNull();
    }

    @Test
    void collectionPrefixOnSubCollection() {
        final PrefixedEmployee e = new PrefixedEmployee();
        e.setEmployeeId("e1");
        e.setPersonId("p1");
        e.setSalary(10);
        service.create(e);

        // every segment named by a class is prefixed, so the child sits under the prefixed parent
        assertStored("fu_person/p1/fu_employee/e1", expected("employee_id", "e1", "person_id", "p1",
            "joining_date", null, "salary", 10L, "phone_numbers", null), "modified_date");
        assertThat(rawDocument("person/p1/fu_employee/e1")).isNull();
        assertThat(rawDocument("person/p1/employee/e1")).isNull();
        assertThat(rawDocument("fu_person/p1/employee/e1")).isNull();

        final Optional<PrefixedEmployee> byId = service.findById(collection(PrefixedPerson.class).withId("p1")
            .subCollection(PrefixedEmployee.class).withId("e1"));
        final List<PrefixedEmployee> all = service.find(collection(PrefixedPerson.class).withId("p1")
            .subCollection(PrefixedEmployee.class));

        // reads use the same path the write stored the entity under
        assertThat(byId).isPresent();
        assertThat(byId.get().getSalary()).isEqualTo(10);
        assertThat(all).hasSize(1);
    }

    private PrefixedEmployee employee(final String personId, final String employeeId) {
        final PrefixedEmployee e = new PrefixedEmployee();
        e.setPersonId(personId);
        e.setEmployeeId(employeeId);
        e.setSalary(10);
        return e;
    }

    private List<AttributeValue<PrefixedEmployee, ?>> employeeKeys(final String personId, final String employeeId) {
        return Arrays.asList(AttributeValue.of(PrefixedEmployee_.personId, personId),
            AttributeValue.of(PrefixedEmployee_.employeeId, employeeId));
    }

    @Test
    void collectionPrefixOnThreeLevelChain() {
        final PrefixedTimesheet t = new PrefixedTimesheet();
        t.setPersonId("p1");
        t.setEmployeeId("e1");
        t.setTimesheetId("t1");
        t.setHours(8);
        service.create(t);

        // every class-named ancestor carries the prefix, so the chain sits under the real parents
        assertStored("fu_person/p1/fu_employee/e1/fu_timesheet/t1",
            expected("timesheet_id", "t1", "employee_id", "e1", "person_id", "p1", "hours", 8L));
        assertThat(rawDocument("person/p1/employee/e1/fu_timesheet/t1")).isNull();
        assertThat(rawDocument("person/p1/fu_employee/e1/fu_timesheet/t1")).isNull();

        final List<PrefixedTimesheet> chained = service.find(collection(PrefixedPerson.class).withId("p1")
            .subCollection(PrefixedEmployee.class).withId("e1").subCollection(PrefixedTimesheet.class));
        final Optional<PrefixedTimesheet> byKeys = service.findById(QueryBuilder.withKeys(Arrays.asList(
            AttributeValue.of(PrefixedTimesheet_.personId, "p1"), AttributeValue.of(PrefixedTimesheet_.employeeId, "e1"),
            AttributeValue.of(PrefixedTimesheet_.timesheetId, "t1"))));
        final List<PrefixedTimesheet> group = service.find(collectionGroup(PrefixedTimesheet.class));

        assertThat(chained).hasSize(1);
        assertThat(byKeys).isPresent();
        assertThat(byKeys.get().getHours()).isEqualTo(8);
        assertThat(group).hasSize(1);

        service.delete(t);
        assertThat(rawDocument("fu_person/p1/fu_employee/e1/fu_timesheet/t1")).isNull();
    }

    @Test
    void collectionPrefixBatchAndTransactionWriteChildUnderThePrefixedParent() {
        service.writeInBatch(batch -> batch.create(employee("p1", "e1")));
        service.runTransaction(tx -> tx.create(employee("p1", "e2")));

        assertThat(rawDocument("fu_person/p1/fu_employee/e1")).isNotNull();
        assertThat(rawDocument("fu_person/p1/fu_employee/e2")).isNotNull();
        assertThat(rawDocument("person/p1/fu_employee/e1")).isNull();
        assertThat(rawDocument("person/p1/fu_employee/e2")).isNull();
    }

    @Test
    void collectionPrefixWithKeysFindsTheChild() {
        service.create(employee("p1", "e1"));

        final Optional<PrefixedEmployee> byKeys = service.findById(QueryBuilder.withKeys(employeeKeys("p1", "e1")));

        assertThat(byKeys).isPresent();
        assertThat(byKeys.get().getSalary()).isEqualTo(10);
        assertThat(QueryBuilder.withKeys(employeeKeys("p1", "e1"))
            .resolvePath(PersistenceConfig.builder().collectionPrefix("fu_").build()))
            .isEqualTo("fu_person/p1/fu_employee/e1");
    }

    @Test
    void collectionPrefixUpdateFieldsByKeysSingleField() {
        service.create(employee("p1", "e1"));

        service.updateFields(employeeKeys("p1", "e1"), "salary", 20);

        assertThat(rawDocument("fu_person/p1/fu_employee/e1").get("salary")).isEqualTo(20L);
        assertThat(rawDocument("person/p1/fu_employee/e1")).isNull();
    }

    @Test
    void collectionPrefixUpdateFieldsByKeysTranslatesNames() {
        service.create(employee("p1", "e1"));
        final Map<String, Object> fields = new HashMap<>();
        fields.put("salary", 30);
        fields.put("phoneNumbers", Collections.singletonMap("home", "1"));

        service.updateFields(employeeKeys("p1", "e1"), fields);

        final Map<String, Object> raw = rawDocument("fu_person/p1/fu_employee/e1");
        assertThat(raw.get("salary")).isEqualTo(30L);
        assertThat(raw.get("phone_numbers")).isEqualTo(Collections.singletonMap("home", "1"));
        assertThat(raw).doesNotContainKey("phoneNumbers");
    }

    @Test
    void collectionPrefixUpdateFieldsByKeysFailsWhenTheDocumentIsAbsent() {
        assertThatThrownBy(() -> service.updateFields(employeeKeys("p1", "missing"), "salary", 1))
            .isExactlyInstanceOf(PersistenceException.class);
        assertThat(rawDocument("fu_person/p1/fu_employee/missing")).isNull();
    }

    @Test
    void collectionPrefixUpdateFieldsByKeysStoresADateAsATimestamp() {
        service.create(employee("p1", "e1"));
        final Date joined = new Date(1_700_000_000_000L);

        service.updateFields(employeeKeys("p1", "e1"), "joiningDate", joined);

        final Map<String, Object> raw = rawDocument("fu_person/p1/fu_employee/e1");
        assertThat(raw.get("joining_date")).isEqualTo(Timestamp.of(joined));
        assertThat(raw).doesNotContainKey("joiningDate");
    }

    @Test
    void updateFieldsByKeysStoresAnInstantAsATimestamp() {
        final Product product = new Product();
        product.setId("pr1");
        service.create(product);
        final Instant released = Instant.parse("2024-03-01T10:15:30Z");

        service.updateFields(List.of(AttributeValue.of(Product_.id, "pr1")), "releasedAt", released);

        assertThat(rawDocument("product/pr1").get("released_at")).isEqualTo(Timestamp.ofTimeSecondsAndNanos(
            released.getEpochSecond(), released.getNano()));
    }

    @Test
    void collectionPrefixUpdateFieldsByKeysFailsWithAMissingIdOrParentKey() {
        service.create(employee("p1", "e1"));

        assertThatThrownBy(() -> service.updateFields(
            List.of(AttributeValue.of(PrefixedEmployee_.personId, "p1")), "salary", 1))
            .isExactlyInstanceOf(PersistenceException.class);
        assertThatThrownBy(() -> service.updateFields(
            List.of(AttributeValue.of(PrefixedEmployee_.employeeId, "e1")), "salary", 1))
            .isExactlyInstanceOf(PersistenceException.class);
        assertThat(rawDocument("fu_person/p1/fu_employee/e1").get("salary")).isEqualTo(10L);
    }

    @Test
    void updateFieldsByKeysRejectsANameThatIsNotAStoredProperty() {
        service.create(audit("a1", "x"));

        assertThatThrownBy(() -> service.updateFields(
            List.of(AttributeValue.of(SnakeAudit_.id, "a1")), "displayNam", "y"))
            .isExactlyInstanceOf(IllegalArgumentException.class).hasMessageContaining("displayNam");
    }

    @Test
    void aGeneratedIdIsStoredUnderTheTranslatedKeyOnly() {
        final PrefixedPerson created = new PrefixedPerson();
        created.setName("Generated");

        service.create(created);

        assertThat(created.getPersonId()).isNotBlank();
        final Map<String, Object> raw = rawDocument("person/" + created.getPersonId());
        assertThat(raw).containsEntry("person_id", created.getPersonId()).doesNotContainKey("personId");
    }

    @Test
    void collectionPrefixUpdateFieldsByPathStaysLiteral() {
        service.create(employee("p1", "e1"));

        service.updateFields("fu_person/p1/fu_employee/e1", "salary", 40);

        assertThat(rawDocument("fu_person/p1/fu_employee/e1").get("salary")).isEqualTo(40L);
    }

    @Test
    void collectionPrefixBatchAndTransactionUpdateByKeys() {
        service.create(employee("p1", "e1"));
        service.create(employee("p1", "e2"));

        service.writeInBatch(batch -> batch.update(employeeKeys("p1", "e1"), "salary", 50));
        service.runTransaction(tx -> {
            tx.update(employeeKeys("p1", "e2"), "salary", 60);
            return null;
        });

        assertThat(rawDocument("fu_person/p1/fu_employee/e1").get("salary")).isEqualTo(50L);
        assertThat(rawDocument("fu_person/p1/fu_employee/e2").get("salary")).isEqualTo(60L);
    }

    @Test
    void collectionPrefixOnLiteralParentSubCollection() {
        final LiteralParentEmployee e = new LiteralParentEmployee();
        e.setStaffId("s1");
        e.setPersonId("p1");
        e.setSalary(20);
        service.create(e);

        // a literal parent collection is written as given, so the parent segment keeps "fu_person"
        assertStored("fu_person/p1/fu_staff/s1", expected("staff_id", "s1", "person_id", "p1", "salary", 20L));
        assertThat(rawDocument("person/p1/fu_staff/s1")).isNull();

        final Optional<LiteralParentEmployee> byId = service.findById(collection(PrefixedPerson.class).withId("p1")
            .subCollection(LiteralParentEmployee.class).withId("s1"));
        final List<LiteralParentEmployee> all = service.find(collection(PrefixedPerson.class).withId("p1")
            .subCollection(LiteralParentEmployee.class));

        // read where 2.0.0 read it, which is where it is written
        assertThat(byId).isPresent();
        assertThat(byId.get().getSalary()).isEqualTo(20);
        assertThat(all).hasSize(1);
    }

    @Test
    void collectionPrefixOnAttributeKeyedPath() {
        final PrefixedPerson p = new PrefixedPerson();
        p.setPersonId("p1");
        p.setName("Ada");
        p.setAge(30);
        p.setTags(Arrays.asList("t"));
        service.create(p);
        assertThat(rawDocument("person/p1")).isNull();
        final Map<String, Object> before = rawDocument("fu_person/p1");
        assertThat(before).isNotNull();

        service.set(SetAttribute.<PrefixedPerson, String, String>withKeys(PrefixedPerson_.personId, "p1")
            .set(PrefixedPerson_.name, "Grace"));

        final Map<String, Object> afterSet = assertStored("fu_person/p1", expected("person_id", "p1", "name", "Grace",
            "age", 30L, "tags", Arrays.asList("t")), "created", "last_modified");
        assertThat(afterSet).doesNotContainKey("lastModified");
        assertThat((Timestamp) afterSet.get("last_modified")).isGreaterThanOrEqualTo((Timestamp) before.get("last_modified"));
        assertThat(rawDocument("person/p1")).isNull();

        service.remove(RemoveAttribute.<PrefixedPerson, String, String>withKeys(PrefixedPerson_.personId, "p1")
            .remove(PrefixedPerson_.age));

        final Map<String, Object> after = assertStored("fu_person/p1", expected("person_id", "p1",
            "name", "Grace", "tags", Arrays.asList("t")), "created", "last_modified");
        assertThat(after).doesNotContainKey("age").doesNotContainKey("lastModified");
        assertThat(rawDocument("person/p1")).isNull();
    }

    @Test
    void snakeCaseSetAttribute() {
        service.create(audit("a1", "x"));

        service.set(SetAttribute.<SnakeAudit, String, String>withKeys(SnakeAudit_.id, "a1")
            .set(SnakeAudit_.displayName, "y"));

        final Map<String, Object> raw = assertStored("audit/a1",
            expected("id", "a1", "display_name", "y", "amount", null), "created_at", "updated_at");
        assertThat(raw).doesNotContainKey("displayName").doesNotContainKey("updatedAt");
    }

    @Test
    void snakeCaseUpdateAttribute() {
        service.create(audit("a1", "x"));

        service.update(UpdateAttribute.<SnakeAudit, String, String>withKeys(SnakeAudit_.id, "a1")
            .update(SnakeAudit_.displayName, "y"));

        final Map<String, Object> raw = assertStored("audit/a1",
            expected("id", "a1", "display_name", "y", "amount", null), "created_at", "updated_at");
        assertThat(raw).doesNotContainKey("displayName").doesNotContainKey("updatedAt");
    }

    @Test
    void snakeCaseRemoveAttribute() {
        service.create(audit("a1", "x"));

        service.remove(RemoveAttribute.<SnakeAudit, String, String>withKeys(SnakeAudit_.id, "a1")
            .remove(SnakeAudit_.displayName));

        final Map<String, Object> raw = assertStored("audit/a1", expected("id", "a1", "amount", null),
            "created_at", "updated_at");
        assertThat(raw).doesNotContainKey("display_name").doesNotContainKey("displayName");
    }

    @Test
    void snakeCaseSetEntityAttribute() {
        service.create(audit("a1", "x"));
        final SnakeAudit changed = audit("a1", "y");
        changed.setCreatedAt(java.time.LocalDateTime.now());

        service.set(changed, SnakeAudit_.displayName);

        final Map<String, Object> raw = rawDocument("audit/a1");
        assertThat(raw.get("display_name")).isEqualTo("y");
        assertThat(raw).doesNotContainKey("displayName").doesNotContainKey("updatedAt");
    }

    /**
     * The naming strategy belongs to the service: a service without one, created after the
     * SNAKE_CASE service, writes the same class under the Java names, and the SNAKE_CASE service
     * keeps writing snake-case names.
     */
    @Test
    void snakeCaseAndPlainServicesWriteTheSameClassUnderTheirOwnNames() {
        final PersistenceService none = PersistenceServiceFactory.create(firestore);
        service.create(audit("a1", "x"));
        none.create(audit("a2", "x"));
        final SnakeAudit changed = audit("a2", "y");
        changed.setCreatedAt(java.time.LocalDateTime.now());

        none.set(changed, SnakeAudit_.displayName);
        none.set(SetAttribute.<SnakeAudit, String, String>withKeys(SnakeAudit_.id, "a2")
            .set(SnakeAudit_.displayName, "z"));
        none.writeInBatch(batch -> batch.update(UpdateAttribute.<SnakeAudit, String, String>withKeys(SnakeAudit_.id, "a2")
            .update(SnakeAudit_.amount, java.math.BigDecimal.ONE)));
        service.set(SetAttribute.<SnakeAudit, String, String>withKeys(SnakeAudit_.id, "a1")
            .set(SnakeAudit_.displayName, "s"));

        final Map<String, Object> plain = assertStored("audit/a2",
            expected("id", "a2", "displayName", "z", "amount", 1.0), "createdAt", "updatedAt");
        assertThat(plain).doesNotContainKey("display_name").doesNotContainKey("updated_at");
        final Map<String, Object> snake = assertStored("audit/a1",
            expected("id", "a1", "display_name", "s", "amount", null), "created_at", "updated_at");
        assertThat(snake).doesNotContainKey("displayName").doesNotContainKey("updatedAt");
        assertThat(none.findById(collection(SnakeAudit.class).withId("a2")).orElseThrow().getDisplayName()).isEqualTo("z");
        assertThat(service.findById(collection(SnakeAudit.class).withId("a1")).orElseThrow().getDisplayName()).isEqualTo("s");
    }

    @Test
    void snakeCaseBatchAndTransactionSetAttribute() {
        service.create(audit("a1", "x"));
        service.create(audit("a2", "x"));

        service.writeInBatch(batch -> batch.set(SetAttribute.<SnakeAudit, String, String>withKeys(SnakeAudit_.id, "a1")
            .set(SnakeAudit_.displayName, "b")));
        service.runTransaction(tx -> {
            tx.set(SetAttribute.<SnakeAudit, String, String>withKeys(SnakeAudit_.id, "a2")
                .set(SnakeAudit_.displayName, "t"));
            return null;
        });

        final Map<String, Object> batched = rawDocument("audit/a1");
        assertThat(batched.get("display_name")).isEqualTo("b");
        assertThat(batched).doesNotContainKey("displayName").doesNotContainKey("updatedAt");
        final Map<String, Object> transacted = rawDocument("audit/a2");
        assertThat(transacted.get("display_name")).isEqualTo("t");
        assertThat(transacted).doesNotContainKey("displayName").doesNotContainKey("updatedAt");
    }

    @Test
    void snakeCaseSelectByAttribute() {
        service.create(audit("a1", "x"));

        final List<SnakeAudit> found = service.find(collection(SnakeAudit.class).select(SnakeAudit_.displayName));

        assertThat(found).hasSize(1);
        assertThat(found.get(0).getDisplayName()).isEqualTo("x");
        assertThat(found.get(0).getAmount()).isNull();
    }
}
