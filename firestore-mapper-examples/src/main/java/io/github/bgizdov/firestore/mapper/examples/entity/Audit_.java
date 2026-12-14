package io.github.bgizdov.firestore.mapper.examples.entity;

import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.Attributes;
import io.github.bgizdov.firestore.mapper.metadata.Metadata;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Date;

// tag::audit-metadata[]
@Metadata(Audit.class)
public final class Audit_ {

    public static final Attribute<Audit, String> id = Attributes.attribute(Audit.class, "id");
    public static final Attribute<Audit, LocalDateTime> createdAt = Attributes.attribute(Audit.class, "createdAt");
    public static final Attribute<Audit, LocalDateTime> updatedAt = Attributes.attribute(Audit.class, "updatedAt");
    public static final Attribute<Audit, Date> day = Attributes.attribute(Audit.class, "day");
    public static final Attribute<Audit, LocalDate> reviewDate = Attributes.attribute(Audit.class, "reviewDate");
}
// end::audit-metadata[]
