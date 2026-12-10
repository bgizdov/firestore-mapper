package io.github.bgizdov.firestore.mapper.it.entity;

import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.Metadata;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Metadata(Schedule.class)
public class Schedule_ {

    public static volatile Attribute<Schedule, String> id;
    public static volatile Attribute<Schedule, LocalDate> day;
    public static volatile Attribute<Schedule, LocalDateTime> moment;
}
