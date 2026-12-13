package io.github.bgizdov.firestore.mapper.it.entity;

import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.Attributes;
import io.github.bgizdov.firestore.mapper.metadata.MapAttribute;
import io.github.bgizdov.firestore.mapper.metadata.Metadata;

import java.util.Date;

@Metadata(PrefixedEmployee.class)
public class PrefixedEmployee_ {

    public static final Attribute<PrefixedEmployee, String> employeeId =
            Attributes.attribute(PrefixedEmployee.class, "employeeId");
    public static final Attribute<PrefixedEmployee, String> personId =
            Attributes.attribute(PrefixedEmployee.class, "personId");
    public static final Attribute<PrefixedEmployee, Date> joiningDate =
            Attributes.attribute(PrefixedEmployee.class, "joiningDate");
    public static final Attribute<PrefixedEmployee, Integer> salary =
            Attributes.attribute(PrefixedEmployee.class, "salary");
    public static final MapAttribute<PrefixedEmployee, String, String> phoneNumbers =
            Attributes.mapAttribute(PrefixedEmployee.class, "phoneNumbers");
    public static final Attribute<PrefixedEmployee, Date> modifiedDate =
            Attributes.attribute(PrefixedEmployee.class, "modifiedDate");
}
