package io.github.bgizdov.firestore.mapper.examples.docs;

import static io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder.collection;
import static io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder.collectionGroup;

import io.github.bgizdov.firestore.mapper.PersistenceService;
import io.github.bgizdov.firestore.mapper.examples.entity.Employee;
import io.github.bgizdov.firestore.mapper.examples.entity.Person;
import io.github.bgizdov.firestore.mapper.examples.entity.Timesheet;
import java.util.List;
import java.util.Optional;

public class SubCollectionExamples {

    public Employee createChild(final PersistenceService service) {
        // tag::create-child[]
        final Employee employee = new Employee();
        employee.setEmployeeId("e1");
        employee.setPersonId("p1"); // the parent id: stored at person/p1/employee/e1
        employee.setSalary(1500);
        final Employee created = service.create(employee);
        // end::create-child[]
        return created;
    }

    public Timesheet createGrandchild(final PersistenceService service) {
        // tag::create-grandchild[]
        final Timesheet timesheet = new Timesheet();
        timesheet.setTimesheetId("t1");
        timesheet.setEmployeeId("e1");
        timesheet.setPersonId("p1"); // stored at person/p1/employee/e1/timesheet/t1
        timesheet.setHours(38);
        final Timesheet created = service.create(timesheet);
        // end::create-grandchild[]
        return created;
    }

    public List<Employee> childrenOfOneParent(final PersistenceService service) {
        // tag::query-sub-collection[]
        final List<Employee> employees = service.find(
            collection(Person.class).withId("p1").subCollection(Employee.class));
        // end::query-sub-collection[]
        return employees;
    }

    public Optional<Employee> oneChild(final PersistenceService service) {
        // tag::find-child[]
        final Optional<Employee> employee = service.findById(
            collection(Person.class).withId("p1").subCollection(Employee.class).withId("e1"));
        // end::find-child[]
        return employee;
    }

    public List<Timesheet> acrossAllParents(final PersistenceService service) {
        // tag::query-group[]
        final List<Timesheet> all = service.find(collectionGroup(Timesheet.class));
        // end::query-group[]
        return all;
    }
}
