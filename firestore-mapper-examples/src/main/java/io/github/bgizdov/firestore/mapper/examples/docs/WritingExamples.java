package io.github.bgizdov.firestore.mapper.examples.docs;

import static io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder.collection;

import com.google.cloud.firestore.WriteResult;
import io.github.bgizdov.firestore.mapper.PersistenceService;
import io.github.bgizdov.firestore.mapper.exception.OptimisticLockException;
import io.github.bgizdov.firestore.mapper.examples.entity.Account;
import io.github.bgizdov.firestore.mapper.examples.entity.Employee;
import io.github.bgizdov.firestore.mapper.examples.entity.Employee_;
import io.github.bgizdov.firestore.mapper.examples.entity.Person;
import io.github.bgizdov.firestore.mapper.examples.entity.Person_;
import io.github.bgizdov.firestore.mapper.metadata.AttributeValue;
import io.github.bgizdov.firestore.mapper.metadata.RemoveAttribute;
import io.github.bgizdov.firestore.mapper.metadata.SetAttribute;
import io.github.bgizdov.firestore.mapper.metadata.UpdateAttribute;
import io.github.bgizdov.firestore.mapper.metadata.ValuePath;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class WritingExamples {

    public Person create(final PersistenceService service) {
        // tag::create[]
        final Person person = new Person();
        person.setName("Ada");
        person.setAge(30);
        final Person created = service.create(person);
        final String generatedId = created.getPersonId();
        // end::create[]
        return created;
    }

    public List<WriteResult> setMerge(final PersistenceService service) {
        // tag::set-merge[]
        final Person person = new Person();
        person.setPersonId("p1");
        person.setName("Grace");
        final List<WriteResult> results = service.set(person); // age is written as null, the create time is left out
        // end::set-merge[]
        return results;
    }

    public List<WriteResult> setOverwrite(final PersistenceService service) {
        // tag::set-overwrite[]
        final Person person = new Person();
        person.setPersonId("p1");
        person.setName("Grace");
        final List<WriteResult> results = service.setOverwrite(person);
        // end::set-overwrite[]
        return results;
    }

    public WriteResult setOneField(final PersistenceService service) {
        // tag::set-field[]
        final Person person = new Person();
        person.setPersonId("p1");
        person.setAge(41);
        final WriteResult result = service.set(person, Person_.age); // only age is written
        // end::set-field[]
        return result;
    }

    public WriteResult setByKey(final PersistenceService service) {
        // tag::set-attribute[]
        final WriteResult result = service.set(
            SetAttribute.<Employee, String, String>withKeys(Employee_.employeeId, "e1")
                .withKey(Employee_.personId, "p1")
                .set(Employee_.salary, 120)
                .set(Employee_.phoneNumbers, "home", "1"));
        // end::set-attribute[]
        return result;
    }

    public WriteResult updateByKey(final PersistenceService service) {
        // tag::update[]
        final WriteResult result = service.update(
            UpdateAttribute.<Person, String, String>withKeys(Person_.personId, "p1")
                .update(Person_.name, "Grace")
                .update(Person_.age, 51));
        // end::update[]
        return result;
    }

    public WriteResult updateMapEntryAndPath(final PersistenceService service) {
        // tag::update-map[]
        final WriteResult result = service.update(
            UpdateAttribute.<Employee, String, String>withKeys(Employee_.employeeId, "e1")
                .withKey(Employee_.personId, "p1")
                .update(Employee_.phoneNumbers, "home", "1")
                .update(ValuePath.of(130, "salary")));
        // end::update-map[]
        return result;
    }

    public WriteResult updateFieldsOne(final PersistenceService service) {
        // tag::update-fields[]
        final WriteResult result = service.updateFields("person/p1", "age", 41);
        // end::update-fields[]
        return result;
    }

    public WriteResult updateFieldsMap(final PersistenceService service) {
        // tag::update-fields-map[]
        final Map<String, Object> fields = new HashMap<>();
        fields.put("name", "Grace");
        fields.put("age", 51);
        final WriteResult result = service.updateFields("person/p1", fields);
        // end::update-fields-map[]
        return result;
    }

    public WriteResult updateFieldsByKeys(final PersistenceService service) {
        // tag::update-fields-keys[]
        final List<AttributeValue<Employee, ?>> keys = Arrays.asList(
            AttributeValue.of(Employee_.personId, "p1"),
            AttributeValue.of(Employee_.employeeId, "e1"));
        final WriteResult result = service.updateFields(keys, "salary", 1600);
        // end::update-fields-keys[]
        return result;
    }

    public WriteResult updateFieldsByKeysMap(final PersistenceService service) {
        // tag::update-fields-keys-map[]
        final List<AttributeValue<Employee, ?>> keys = Arrays.asList(
            AttributeValue.of(Employee_.personId, "p1"),
            AttributeValue.of(Employee_.employeeId, "e1"));
        final Map<String, Object> fields = new HashMap<>();
        fields.put("salary", 1700);
        fields.put("joiningDate", new Date());
        final WriteResult result = service.updateFields(keys, fields);
        // end::update-fields-keys-map[]
        return result;
    }

    public WriteResult removeFields(final PersistenceService service) {
        // tag::remove[]
        final WriteResult result = service.remove(
            RemoveAttribute.<Employee, String, String>withKeys(Employee_.employeeId, "e1")
                .withKey(Employee_.personId, "p1")
                .remove(Employee_.salary)
                .removeMapKey(Employee_.phoneNumbers, "home"));
        // end::remove[]
        return result;
    }

    public List<WriteResult> delete(final PersistenceService service) {
        // tag::delete[]
        final Person person = new Person();
        person.setPersonId("p1");
        final List<WriteResult> results = service.delete(person);
        // end::delete[]
        return results;
    }

    public void versionedUpdate(final PersistenceService service) {
        // tag::version[]
        final Account account = service.findById(collection(Account.class).withId("a1")).orElseThrow();
        account.setBalance(account.getBalance() + 10);
        try {
            service.set(account);
        } catch (final OptimisticLockException e) {
            // somebody else wrote the document: read it again and retry
        }
        // end::version[]
    }
}
