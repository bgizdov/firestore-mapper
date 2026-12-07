package in.kuros.jfirebase.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.cloud.Timestamp;
import in.kuros.jfirebase.exception.PersistenceException;
import in.kuros.jfirebase.it.entity.Employee;
import in.kuros.jfirebase.it.entity.Employee_;
import in.kuros.jfirebase.it.entity.Person;
import in.kuros.jfirebase.it.entity.Person_;
import in.kuros.jfirebase.metadata.AttributeValue;
import in.kuros.jfirebase.metadata.AttributeValueBuilder;
import in.kuros.jfirebase.metadata.RemoveAttribute;
import in.kuros.jfirebase.metadata.SetAttribute;
import in.kuros.jfirebase.metadata.UpdateAttribute;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

/** Characterises what the write operations store, by reading the documents back with the plain SDK. */
class WriteOperationsIT extends EmulatorTestSupport {

    private Person person(final String id, final String name, final Integer age) {
        final Person p = new Person();
        p.setPersonId(id);
        p.setName(name);
        p.setAge(age);
        return p;
    }

    @Test
    void createGeneratesIdWhenMissing() {
        final Person created = service.create(person(null, "Ada", 30));

        assertThat(created.getPersonId()).isNotBlank();
        assertThat(rawDocument("person/" + created.getPersonId())).containsEntry("name", "Ada");
    }

    @Test
    void createSetsCreateAndUpdateTime() {
        service.create(person("p1", "Ada", 30));

        final Map<String, Object> raw = rawDocument("person/p1");
        assertThat(raw.get("created")).isInstanceOf(Timestamp.class);
        assertThat(raw.get("lastModified")).isInstanceOf(Timestamp.class);
    }

    @Test
    void createFailsWhenIdExists() {
        service.create(person("p1", "Ada", 30));

        assertThatThrownBy(() -> service.create(person("p1", "Bob", 31)))
            .isExactlyInstanceOf(PersistenceException.class);
    }

    @Test
    void setCreatesWhenAbsent() {
        service.set(person("p1", "Ada", 30));

        assertThat(rawDocument("person/p1")).containsEntry("name", "Ada").containsEntry("age", 30L);
    }

    @Test
    void setMergesExistingFields() {
        service.create(person("p1", "Ada", 30));

        service.set(person("p1", "Grace", null));

        final Map<String, Object> raw = rawDocument("person/p1");
        assertThat(raw).containsEntry("name", "Grace");
        // a null field is written as an explicit null, so the merge overwrites the stored age
        assertThat(raw).containsKey("age");
        assertThat(raw.get("age")).isNull();
    }

    @Test
    void setOverwriteReplacesDocument() {
        service.create(person("p1", "Ada", 30));

        service.setOverwrite(person("p1", "Grace", null));

        final Map<String, Object> raw = rawDocument("person/p1");
        assertThat(raw).containsEntry("name", "Grace");
        assertThat(raw).containsKey("age");
        assertThat(raw.get("age")).isNull();
    }

    @Test
    void setSingleAttribute() {
        service.create(person("p1", "Ada", 30));

        service.set(person("p1", "Ignored", 41), Person_.age);

        final Map<String, Object> raw = rawDocument("person/p1");
        assertThat(raw).containsEntry("age", 41L).containsEntry("name", "Ada");
    }

    @Test
    void setAttributeValues() {
        service.create(person("p1", "Ada", 30));
        final AttributeValueBuilder<Person> values =
            AttributeValue.with(Person_.name, "Grace").with(Person_.age, 50);
        final SetAttribute<Person> set = SetAttribute.<Person, String, String>withKeys(Person_.personId, "p1");
        for (final AttributeValue<Person, ?> value : values.build()) {
            set.set(value);
        }

        service.set(set);

        assertThat(rawDocument("person/p1")).containsEntry("name", "Grace").containsEntry("age", 50L);
    }

    @Test
    void setMapKey() {
        final Employee employee = employee("p1", "e1");
        final Map<String, String> phones = new HashMap<>();
        phones.put("home", "0");
        phones.put("office", "9");
        employee.setPhoneNumbers(phones);
        service.create(employee);

        service.set(SetAttribute.<Employee, String, String>withKeys(Employee_.employeeId, "e1")
            .withKey(Employee_.personId, "p1")
            .set(Employee_.phoneNumbers, "home", "1"));

        final Map<String, Object> raw = rawDocument("person/p1/employee/e1");
        assertThat(raw.get("phoneNumbers")).isInstanceOf(Map.class);
        @SuppressWarnings("unchecked")
        final Map<String, Object> stored = (Map<String, Object>) raw.get("phoneNumbers");
        assertThat(stored).containsEntry("home", "1").containsEntry("office", "9").hasSize(2);
    }

    @Test
    void updateAttribute() {
        service.create(person("p1", "Ada", 30));

        service.update(UpdateAttribute.<Person, String, String>withKeys(Person_.personId, "p1")
            .update(Person_.name, "Grace")
            .update(Person_.age, 51));

        assertThat(rawDocument("person/p1")).containsEntry("name", "Grace").containsEntry("age", 51L);
    }

    @Test
    void updateFailsWhenDocumentAbsent() {
        assertThatThrownBy(() -> service.update(
            UpdateAttribute.<Person, String, String>withKeys(Person_.personId, "missing")
                .update(Person_.name, "Grace")))
            .isExactlyInstanceOf(PersistenceException.class);
    }

    @Test
    void updateFieldsByPathSingle() {
        service.create(person("p1", "Ada", 30));

        service.updateFields("person/p1", "age", 41);

        assertThat(rawDocument("person/p1")).containsEntry("age", 41L).containsEntry("name", "Ada");
    }

    @Test
    void updateFieldsByPathMap() {
        service.create(person("p1", "Ada", 30));
        final Map<String, Object> fields = new HashMap<>();
        fields.put("name", "B");
        fields.put("age", 2);

        service.updateFields("person/p1", fields);

        assertThat(rawDocument("person/p1")).containsEntry("name", "B").containsEntry("age", 2L);
    }

    @Test
    void removeFieldAndMapKey() {
        final Employee employee = employee("p1", "e1");
        employee.setSalary(100);
        final Map<String, String> phones = new HashMap<>();
        phones.put("home", "0");
        phones.put("office", "9");
        employee.setPhoneNumbers(phones);
        service.create(employee);

        service.remove(RemoveAttribute.<Employee, String, String>withKeys(Employee_.employeeId, "e1")
            .withKey(Employee_.personId, "p1")
            .remove(Employee_.salary)
            .removeMapKey(Employee_.phoneNumbers, "home"));

        final Map<String, Object> raw = rawDocument("person/p1/employee/e1");
        assertThat(raw).doesNotContainKey("salary");
        @SuppressWarnings("unchecked")
        final Map<String, Object> stored = (Map<String, Object>) raw.get("phoneNumbers");
        assertThat(stored).doesNotContainKey("home").containsEntry("office", "9");
    }

    @Test
    void deleteRemovesDocument() {
        final Person p = service.create(person("p1", "Ada", 30));

        service.delete(p);

        assertThat(rawDocument("person/p1")).isNull();
    }

    @Test
    void subCollectionDocumentPath() {
        service.create(employee("p1", "e1"));

        assertThat(rawDocument("person/p1/employee/e1")).isNotNull();
    }

    private Employee employee(final String personId, final String employeeId) {
        final Employee e = new Employee();
        e.setPersonId(personId);
        e.setEmployeeId(employeeId);
        return e;
    }
}
