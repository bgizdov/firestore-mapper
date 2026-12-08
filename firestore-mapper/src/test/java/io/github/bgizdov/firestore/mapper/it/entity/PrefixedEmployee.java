package io.github.bgizdov.firestore.mapper.it.entity;

import io.github.bgizdov.firestore.mapper.entity.Entity;
import io.github.bgizdov.firestore.mapper.entity.Id;
import io.github.bgizdov.firestore.mapper.entity.Parent;
import io.github.bgizdov.firestore.mapper.entity.UpdateTime;
import lombok.Data;

import java.util.Date;
import java.util.Map;

@Data
@Entity("employee")
public class PrefixedEmployee {

    @Id
    private String employeeId;

    @Parent(PrefixedPerson.class)
    private String personId;

    private Date joiningDate;
    private Integer salary;
    private Map<String, String> phoneNumbers;

    @UpdateTime
    private Date modifiedDate;
}
