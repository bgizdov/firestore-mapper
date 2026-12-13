package io.github.bgizdov.firestore.mapper.entity;

import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.Attributes;
import io.github.bgizdov.firestore.mapper.metadata.Metadata;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Date;

@Metadata(TemporalClass.class)
public class TemporalClass_ {
    @Id
    public static final Attribute<TemporalClass, String> id = Attributes.attribute(TemporalClass.class, "id");
    public static final Attribute<TemporalClass, Date> birthDay = Attributes.attribute(TemporalClass.class, "birthDay");
    public static final Attribute<TemporalClass, LocalDate> localDay =
            Attributes.attribute(TemporalClass.class, "localDay");
    public static final Attribute<TemporalClass, LocalDateTime> localMoment =
            Attributes.attribute(TemporalClass.class, "localMoment");
}
