package io.github.bgizdov.firestore.mapper.it.entity;

import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.Attributes;
import io.github.bgizdov.firestore.mapper.metadata.Metadata;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Metadata(Schedule.class)
public class Schedule_ {

    public static final Attribute<Schedule, String> id = Attributes.attribute(Schedule.class, "id");
    public static final Attribute<Schedule, LocalDate> day = Attributes.attribute(Schedule.class, "day");
    public static final Attribute<Schedule, LocalDateTime> moment = Attributes.attribute(Schedule.class, "moment");
}
