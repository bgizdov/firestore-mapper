package io.github.bgizdov.firestore.mapper.it.entity;

import io.github.bgizdov.firestore.mapper.entity.Entity;
import io.github.bgizdov.firestore.mapper.entity.Id;
import io.github.bgizdov.firestore.mapper.entity.IdReference;
import io.github.bgizdov.firestore.mapper.entity.Parent;
import lombok.Data;

/** Three levels of class parents: {prefix}person/{personId}/{prefix}employee/{employeeId}/{prefix}timesheet/{timesheetId}. */
@Data
@Entity("timesheet")
public class PrefixedTimesheet {

    @Id
    private String timesheetId;

    @Parent(PrefixedEmployee.class)
    private String employeeId;

    @IdReference(PrefixedPerson.class)
    private String personId;

    private Integer hours;
}
