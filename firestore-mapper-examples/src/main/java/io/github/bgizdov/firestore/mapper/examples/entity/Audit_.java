package io.github.bgizdov.firestore.mapper.examples.entity;

import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.Metadata;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Date;

// tag::audit-metadata[]
@Metadata(Audit.class)
public class Audit_ {

    public static volatile Attribute<Audit, String> id;
    public static volatile Attribute<Audit, LocalDateTime> createdAt;
    public static volatile Attribute<Audit, LocalDateTime> updatedAt;
    public static volatile Attribute<Audit, Date> day;
    public static volatile Attribute<Audit, LocalDate> reviewDate;
}
// end::audit-metadata[]
