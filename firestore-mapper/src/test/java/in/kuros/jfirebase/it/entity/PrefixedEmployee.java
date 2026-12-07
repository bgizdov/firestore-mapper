package in.kuros.jfirebase.it.entity;

import in.kuros.jfirebase.entity.Entity;
import in.kuros.jfirebase.entity.Id;
import in.kuros.jfirebase.entity.Parent;
import in.kuros.jfirebase.entity.UpdateTime;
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
