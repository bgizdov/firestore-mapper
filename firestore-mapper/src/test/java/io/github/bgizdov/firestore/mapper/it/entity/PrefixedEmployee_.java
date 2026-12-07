package io.github.bgizdov.firestore.mapper.it.entity;

import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.MapAttribute;
import io.github.bgizdov.firestore.mapper.metadata.Metadata;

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
