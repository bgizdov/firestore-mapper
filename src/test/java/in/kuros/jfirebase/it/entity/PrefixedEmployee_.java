package in.kuros.jfirebase.it.entity;

import in.kuros.jfirebase.metadata.Attribute;
import in.kuros.jfirebase.metadata.MapAttribute;
import in.kuros.jfirebase.metadata.Metadata;

import java.util.Date;

@Metadata(PrefixedEmployee.class)
public class PrefixedEmployee_ {

    public static volatile Attribute<PrefixedEmployee, String> employeeId;
    public static volatile Attribute<PrefixedEmployee, String> personId;
    public static volatile Attribute<PrefixedEmployee, Date> joiningDate;
    public static volatile Attribute<PrefixedEmployee, Integer> salary;
    public static volatile MapAttribute<PrefixedEmployee, String, String> phoneNumbers;
    public static volatile Attribute<PrefixedEmployee, Date> modifiedDate;
}
