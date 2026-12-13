package io.github.bgizdov.firestore.mapper.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.cloud.Timestamp;
import io.github.bgizdov.firestore.mapper.exception.PersistenceException;
import io.github.bgizdov.firestore.mapper.it.entity.Employee;
import io.github.bgizdov.firestore.mapper.it.entity.Employee_;
import io.github.bgizdov.firestore.mapper.it.entity.Person;
import io.github.bgizdov.firestore.mapper.it.entity.Person_;
import io.github.bgizdov.firestore.mapper.metadata.AttributeValue;
import io.github.bgizdov.firestore.mapper.metadata.AttributeValueBuilder;
import io.github.bgizdov.firestore.mapper.metadata.RemoveAttribute;
import io.github.bgizdov.firestore.mapper.metadata.SetAttribute;
import io.github.bgizdov.firestore.mapper.metadata.UpdateAttribute;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Characterises what the write operations store, by reading the documents back with the plain SDK.
 * Every test pins the complete key set of the stored document, the value of every non-timestamp key
 * and, for writes to existing documents, what happened to the create and update timestamps.
 */
class WriteOperationsIT extends EmulatorTestSupport {

    private static final List<String> TAGS = Arrays.asList("t");
    private static final String PERSON = "person/p1";
    private static final String EMPLOYEE = "person/p1/employee/e1";
    private static final String[] PERSON_TIMES = {"created", "lastModified"};
    private static final String[] EMPLOYEE_TIMES = {"modifiedDate"};

    private Person person(final String id, final String name, final Integer age) {
        final Person p = new Person();
        p.setPersonId(id);
        p.setName(name);
        p.setAge(age);
        p.setTags(TAGS);
        return p;
    }

    private Employee employee(final String personId, final String employeeId) {
        final Employee e = new Employee();
        e.setPersonId(personId);
        e.setEmployeeId(employeeId);
        return e;
    }

    private Employee employeeWithPhonesAndSalary() {
        final Employee employee = employee("p1", "e1");
        employee.setSalary(100);
        employee.setPhoneNumbers(phones("0", "9"));
        return employee;
    }

    private static Map<String, String> phones(final String home, final String office) {
        final Map<String, String> phones = new HashMap<>();
        if (home != null) {
            phones.put("home", home);
        }
        if (office != null) {
            phones.put("office", office);
        }
        return phones;
    }

    private static Map<String, Object> expected(final Object... keysAndValues) {
        final Map<String, Object> map = new HashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            map.put((String) keysAndValues[i], keysAndValues[i + 1]);
        }
        return map;
    }

    private Map<String, Object> personDoc(final Object name, final Object age) {
        return expected("personId", "p1", "name", name, "age", age, "tags", TAGS);
    }

    private Map<String, Object> employeeDoc(final Object salary, final Object phoneNumbers) {
        return expected("employeeId", "e1", "personId", "p1", "joiningDate", null,
            "salary", salary, "phoneNumbers", phoneNumbers);
    }

    /**
     * Asserts the stored document has exactly the expected keys plus the given timestamp keys, that each
     * timestamp key holds a Firestore {@link Timestamp}, and that every other key has the exact value.
     */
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

    private static Timestamp time(final Map<String, Object> raw, final String key) {
        return (Timestamp) raw.get(key);
    }

    private static void pause() {
        try {
            Thread.sleep(50);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    @Test
    void createGeneratesIdWhenMissing() {
        final Person created = service.create(person(null, "Ada", 30));

        assertThat(created.getPersonId()).isNotBlank();
        final Map<String, Object> expected = personDoc("Ada", 30L);
        // the generated id is stored in the @Id field, like an explicit id
        expected.put("personId", created.getPersonId());
        assertStored("person/" + created.getPersonId(), expected, PERSON_TIMES);
    }

    @Test
    void createSetsCreateAndUpdateTime() {
        service.create(person("p1", "Ada", 30));

        final Map<String, Object> raw = assertStored(PERSON, personDoc("Ada", 30L), PERSON_TIMES);
        assertThat(raw.get("created")).isInstanceOf(Timestamp.class);
        assertThat(raw.get("lastModified")).isInstanceOf(Timestamp.class);
        assertThat(time(raw, "created")).isEqualTo(time(raw, "lastModified"));
    }

    @Test
    void createFailsWhenIdExists() {
        service.create(person("p1", "Ada", 30));
        final Map<String, Object> before = assertStored(PERSON, personDoc("Ada", 30L), PERSON_TIMES);

        assertThatThrownBy(() -> service.create(person("p1", "Bob", 31)))
            .isExactlyInstanceOf(PersistenceException.class);

        assertThat(rawDocument(PERSON)).isEqualTo(before);
    }

    @Test
    void setCreatesWhenAbsent() {
        service.set(person("p1", "Ada", 30));

        // set() never invents a create time: the key is left out, only the update time is stamped
        assertStored(PERSON, personDoc("Ada", 30L), "lastModified");
    }

    @Test
    void setWritesTheCreateTimeTheEntityCarries() {
        final Person person = person("p1", "Ada", 30);
        final Date created = new Date(1_000_000L);
        person.setCreated(created);

        service.set(person);

        final Map<String, Object> raw = assertStored(PERSON, personDoc("Ada", 30L), PERSON_TIMES);
        assertThat(raw.get("created")).isEqualTo(Timestamp.of(created));
    }

    @Test
    void setDoesNotStampTheCreateTimeInMemory() {
        final Person person = person("p1", "Ada", 30);

        service.set(person);

        assertThat(person.getCreated()).isNull();
        assertThat(person.getLastModified()).isNotNull();
    }

    @Test
    void setMergesExistingFields() {
        service.create(person("p1", "Ada", 30));
        final Map<String, Object> before = rawDocument(PERSON);
        pause();

        service.set(person("p1", "Grace", null));

        // a null field is written as an explicit null, so the merge overwrites the stored age
        final Map<String, Object> raw = assertStored(PERSON, personDoc("Grace", null), PERSON_TIMES);
        // the null create time is left out of the write, so merge keeps the stored one
        assertThat(time(raw, "created")).isEqualTo(time(before, "created"));
        assertThat(time(raw, "lastModified")).isGreaterThan(time(before, "lastModified"));
    }

    @Test
    void setOverwriteReplacesDocument() {
        service.create(person("p1", "Ada", 30));
        final Map<String, Object> before = rawDocument(PERSON);
        pause();

        service.setOverwrite(person("p1", "Grace", null));

        // age is stored as an explicit null, not left out
        final Map<String, Object> raw = assertStored(PERSON, personDoc("Grace", null), PERSON_TIMES);
        // overwrite replaces the document, so it stamps both times when the entity carries no create time
        assertThat(time(raw, "created")).isGreaterThan(time(before, "created"));
        assertThat(time(raw, "lastModified")).isGreaterThan(time(before, "lastModified"));
        assertThat(time(raw, "created")).isEqualTo(time(raw, "lastModified"));
    }

    @Test
    void setSingleAttribute() {
        service.create(person("p1", "Ada", 30));
        final Map<String, Object> before = rawDocument(PERSON);
        pause();

        service.set(person("p1", "Ignored", 41), Person_.age);

        final Map<String, Object> raw = assertStored(PERSON, personDoc("Ada", 41L), PERSON_TIMES);
        // set(entity, attribute) touches neither timestamp
        assertThat(time(raw, "created")).isEqualTo(time(before, "created"));
        assertThat(time(raw, "lastModified")).isEqualTo(time(before, "lastModified"));
    }

    @Test
    void setSingleAttributeDoesNotStampTheCreateTimeInMemory() {
        final Person person = person("p1", "Ada", 30);

        service.set(person, Person_.age);

        assertThat(person.getCreated()).isNull();
    }

    @Test
    void setAttributeValues() {
        service.create(person("p1", "Ada", 30));
        final Map<String, Object> before = rawDocument(PERSON);
        pause();
        final AttributeValueBuilder<Person> values =
            AttributeValue.with(Person_.name, "Grace").with(Person_.age, 50);
        final SetAttribute<Person> set = SetAttribute.<Person, String, String>withKeys(Person_.personId, "p1");
        for (final AttributeValue<Person, ?> value : values.build()) {
            set.set(value);
        }

        service.set(set);

        final Map<String, Object> raw = assertStored(PERSON, personDoc("Grace", 50L), PERSON_TIMES);
        // SetAttribute leaves created alone and bumps lastModified
        assertThat(time(raw, "created")).isEqualTo(time(before, "created"));
        assertThat(time(raw, "lastModified")).isGreaterThan(time(before, "lastModified"));
    }

    @Test
    void setMapKey() {
        service.create(employeeWithPhonesAndSalary());
        final Map<String, Object> before = rawDocument(EMPLOYEE);
        pause();

        service.set(SetAttribute.<Employee, String, String>withKeys(Employee_.employeeId, "e1")
            .withKey(Employee_.personId, "p1")
            .set(Employee_.phoneNumbers, "home", "1"));

        final Map<String, Object> raw = assertStored(EMPLOYEE, employeeDoc(100L, phones("1", "9")), EMPLOYEE_TIMES);
        assertThat(time(raw, "modifiedDate")).isGreaterThan(time(before, "modifiedDate"));
    }

    @Test
    void updateAttribute() {
        service.create(person("p1", "Ada", 30));
        final Map<String, Object> before = rawDocument(PERSON);
        pause();

        service.update(UpdateAttribute.<Person, String, String>withKeys(Person_.personId, "p1")
            .update(Person_.name, "Grace")
            .update(Person_.age, 51));

        final Map<String, Object> raw = assertStored(PERSON, personDoc("Grace", 51L), PERSON_TIMES);
        assertThat(time(raw, "created")).isEqualTo(time(before, "created"));
        assertThat(time(raw, "lastModified")).isGreaterThan(time(before, "lastModified"));
    }

    @Test
    void updateFailsWhenDocumentAbsent() {
        assertThatThrownBy(() -> service.update(
            UpdateAttribute.<Person, String, String>withKeys(Person_.personId, "missing")
                .update(Person_.name, "Grace")))
            .isExactlyInstanceOf(PersistenceException.class);

        assertThat(rawDocument("person/missing")).isNull();
    }

    @Test
    void updateFieldsByPathSingle() {
        service.create(person("p1", "Ada", 30));
        final Map<String, Object> before = rawDocument(PERSON);
        pause();

        service.updateFields(PERSON, "age", 41);

        final Map<String, Object> raw = assertStored(PERSON, personDoc("Ada", 41L), PERSON_TIMES);
        // updateFields by path touches neither timestamp
        assertThat(time(raw, "created")).isEqualTo(time(before, "created"));
        assertThat(time(raw, "lastModified")).isEqualTo(time(before, "lastModified"));
    }

    @Test
    void updateFieldsByPathMap() {
        service.create(person("p1", "Ada", 30));
        final Map<String, Object> before = rawDocument(PERSON);
        pause();
        final Map<String, Object> fields = new HashMap<>();
        fields.put("name", "B");
        fields.put("age", 2);

        service.updateFields(PERSON, fields);

        final Map<String, Object> raw = assertStored(PERSON, personDoc("B", 2L), PERSON_TIMES);
        assertThat(time(raw, "created")).isEqualTo(time(before, "created"));
        assertThat(time(raw, "lastModified")).isEqualTo(time(before, "lastModified"));
    }

    @Test
    void removeFieldAndMapKey() {
        service.create(employeeWithPhonesAndSalary());
        final Map<String, Object> before = rawDocument(EMPLOYEE);
        pause();

        service.remove(RemoveAttribute.<Employee, String, String>withKeys(Employee_.employeeId, "e1")
            .withKey(Employee_.personId, "p1")
            .remove(Employee_.salary)
            .removeMapKey(Employee_.phoneNumbers, "home"));

        // salary key is gone entirely; the home key is gone from the map
        final Map<String, Object> expected = employeeDoc(null, phones(null, "9"));
        expected.remove("salary");
        final Map<String, Object> raw = assertStored(EMPLOYEE, expected, EMPLOYEE_TIMES);
        assertThat(raw).doesNotContainKey("salary");
        // remove() does not touch the update time
        assertThat(time(raw, "modifiedDate")).isEqualTo(time(before, "modifiedDate"));
    }

    @Test
    void deleteRemovesDocument() {
        final Person p = service.create(person("p1", "Ada", 30));
        assertThat(rawDocument(PERSON)).isNotNull();

        service.delete(p);

        assertThat(rawDocument(PERSON)).isNull();
    }

    @Test
    void subCollectionDocumentPath() {
        service.create(employeeWithPhonesAndSalary());

        assertStored(EMPLOYEE, employeeDoc(100L, phones("0", "9")), EMPLOYEE_TIMES);
        assertThat(rawDocument("employee/e1")).isNull();
        assertThat(rawDocument(PERSON)).isNull();
    }
}
