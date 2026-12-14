package io.github.bgizdov.firestore.mapper.it.entity;

import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.Attributes;
import io.github.bgizdov.firestore.mapper.metadata.Metadata;

@Metadata(PrefixedTimesheet.class)
public class PrefixedTimesheet_ {

    public static final Attribute<PrefixedTimesheet, String> timesheetId =
            Attributes.attribute(PrefixedTimesheet.class, "timesheetId");
    public static final Attribute<PrefixedTimesheet, String> employeeId =
            Attributes.attribute(PrefixedTimesheet.class, "employeeId");
    public static final Attribute<PrefixedTimesheet, String> personId =
            Attributes.attribute(PrefixedTimesheet.class, "personId");
    public static final Attribute<PrefixedTimesheet, Integer> hours =
            Attributes.attribute(PrefixedTimesheet.class, "hours");
}
