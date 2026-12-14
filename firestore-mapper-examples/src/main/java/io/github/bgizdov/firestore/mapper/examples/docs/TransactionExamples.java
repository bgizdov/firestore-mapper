package io.github.bgizdov.firestore.mapper.examples.docs;

import static io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder.collection;

import com.google.cloud.firestore.WriteResult;
import io.github.bgizdov.firestore.mapper.PersistenceService;
import io.github.bgizdov.firestore.mapper.exception.PersistenceException;
import io.github.bgizdov.firestore.mapper.examples.entity.Employee;
import io.github.bgizdov.firestore.mapper.examples.entity.Employee_;
import io.github.bgizdov.firestore.mapper.examples.entity.Person;
import io.github.bgizdov.firestore.mapper.examples.entity.Person_;
import io.github.bgizdov.firestore.mapper.metadata.AttributeValue;
import io.github.bgizdov.firestore.mapper.metadata.RemoveAttribute;
import io.github.bgizdov.firestore.mapper.metadata.SetAttribute;
import io.github.bgizdov.firestore.mapper.metadata.UpdateAttribute;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

public class TransactionExamples {

    public List<Employee> readThenWrite(final PersistenceService service) {
        // tag::transaction-read-write[]
        final List<Employee> raised = service.runTransaction(tx -> {
            final List<Employee> employees =
                tx.get(collection(Person.class).withId("p1").subCollection(Employee.class));
            employees.forEach(employee -> {
                employee.setSalary(employee.getSalary() + 100);
                tx.set(employee);
            });
            return employees;
        });
        // end::transaction-read-write[]
        return raised;
    }

    public Optional<Employee> transactionFindById(final PersistenceService service) {
        // tag::transaction-find-by-id[]
        final Optional<Employee> employee = service.runTransaction(tx ->
            tx.findById(collection(Person.class).withId("p1")
                .subCollection(Employee.class).withId("e1")));
        // end::transaction-find-by-id[]
        return employee;
    }

    public void transactionWrites(final PersistenceService service) {
        // tag::transaction-writes[]
        service.runTransaction(tx -> {
            final Person person = new Person();
            person.setPersonId("p2");
            person.setName("Bob");
            tx.create(person);

            tx.update(UpdateAttribute.<Person, String, String>withKeys(Person_.personId, "p1")
                .update(Person_.age, 51));
            tx.update("person/p1", "name", "Grace");
            tx.update(Arrays.asList(AttributeValue.of(Employee_.personId, "p1"),
                AttributeValue.of(Employee_.employeeId, "e1")), "salary", 1600);
            tx.remove(RemoveAttribute.<Person, String, String>withKeys(Person_.personId, "p3")
                .remove(Person_.age));

            final Person gone = new Person();
            gone.setPersonId("p4");
            tx.delete(gone);
            return null;
        });
        // end::transaction-writes[]
    }

    public Integer rollback(final PersistenceService service) {
        // tag::transaction-rollback[]
        try {
            return service.runTransaction(tx -> {
                final Person person = new Person();
                person.setPersonId("p5");
                tx.set(person);
                throw new IllegalStateException("stop");
            });
        } catch (final PersistenceException e) {
            // e.getCause() is an ExecutionException whose cause is the IllegalStateException
            return null;
        }
        // end::transaction-rollback[]
    }

    public List<WriteResult> batch(final PersistenceService service) {
        // tag::batch[]
        final List<WriteResult> results = service.writeInBatch(batch -> {
            final Person ada = new Person();
            ada.setPersonId("p1");
            ada.setName("Ada");
            batch.set(ada);

            final Person bob = new Person();
            bob.setPersonId("p2");
            bob.setName("Bob");
            batch.create(bob);

            final Person old = new Person();
            old.setPersonId("p3");
            batch.delete(old);

            batch.update("person/p1", "age", 1);
            batch.update(Arrays.asList(AttributeValue.of(Employee_.personId, "p1"),
                AttributeValue.of(Employee_.employeeId, "e1")), "salary", 1600);
        });
        // end::batch[]
        return results;
    }

    public void batchSetAndOverwrite(final PersistenceService service) {
        // tag::batch-set-overwrite[]
        service.writeInBatch(batch -> {
            final Person grace = new Person();
            grace.setPersonId("p1");
            grace.setName("Grace");
            batch.set(grace);          // merged into the stored document
            final Person ada = new Person();
            ada.setPersonId("p2");
            ada.setName("Ada");
            batch.setOverwrite(ada);   // replaces the stored document
        });
        // end::batch-set-overwrite[]
    }

    public List<WriteResult> batchByAttribute(final PersistenceService service) {
        // tag::batch-attributes[]
        final List<WriteResult> results = service.writeInBatch(batch -> {
            batch.set(SetAttribute.<Employee, String, String>withKeys(Employee_.employeeId, "e1")
                .withKey(Employee_.personId, "p1")
                .set(Employee_.salary, 120));
            batch.update(UpdateAttribute.<Person, String, String>withKeys(Person_.personId, "p1")
                .update(Person_.name, "Grace"));
            batch.remove(RemoveAttribute.<Person, String, String>withKeys(Person_.personId, "p1")
                .remove(Person_.age));
        });
        // end::batch-attributes[]
        return results;
    }
}
