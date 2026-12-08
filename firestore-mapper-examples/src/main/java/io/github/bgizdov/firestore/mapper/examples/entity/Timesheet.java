package io.github.bgizdov.firestore.mapper.examples.entity;

import io.github.bgizdov.firestore.mapper.entity.Entity;
import io.github.bgizdov.firestore.mapper.entity.Id;
import io.github.bgizdov.firestore.mapper.entity.IdReference;
import io.github.bgizdov.firestore.mapper.entity.Parent;
import lombok.Data;

// tag::timesheet[]
@Data
@Entity("timesheet")
public class Timesheet {

    @Id
    private String timesheetId;

    @Parent(Employee.class)
    private String employeeId;

    @IdReference(Person.class)
    private String personId;

    private Integer hours;
}
// end::timesheet[]
