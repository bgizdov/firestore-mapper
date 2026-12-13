package io.github.bgizdov.firestore.mapper.it.entity;

import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.Metadata;

@Metadata(PrefixedTimesheet.class)
public class PrefixedTimesheet_ {

    public static volatile Attribute<PrefixedTimesheet, String> timesheetId;
    public static volatile Attribute<PrefixedTimesheet, String> employeeId;
    public static volatile Attribute<PrefixedTimesheet, String> personId;
    public static volatile Attribute<PrefixedTimesheet, Integer> hours;
}
