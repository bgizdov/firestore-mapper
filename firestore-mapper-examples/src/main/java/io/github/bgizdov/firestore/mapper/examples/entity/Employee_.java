package io.github.bgizdov.firestore.mapper.examples.entity;

import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.Attributes;
import io.github.bgizdov.firestore.mapper.metadata.MapAttribute;
import io.github.bgizdov.firestore.mapper.metadata.Metadata;

import java.util.Date;

// tag::employee-metadata[]
@Metadata(Employee.class)
public final class Employee_ {

    public static final Attribute<Employee, String> employeeId = Attributes.attribute(Employee.class, "employeeId");
    public static final Attribute<Employee, String> personId = Attributes.attribute(Employee.class, "personId");
    public static final Attribute<Employee, Date> joiningDate = Attributes.attribute(Employee.class, "joiningDate");
    public static final Attribute<Employee, Integer> salary = Attributes.attribute(Employee.class, "salary");
    public static final MapAttribute<Employee, String, String> phoneNumbers =
            Attributes.mapAttribute(Employee.class, "phoneNumbers");
    public static final Attribute<Employee, Date> modifiedDate = Attributes.attribute(Employee.class, "modifiedDate");
}
// end::employee-metadata[]
