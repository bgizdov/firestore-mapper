package io.github.bgizdov.firestore.mapper.entity;

import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.Metadata;

import java.util.Date;

@Metadata(TemporalClass.class)
public class TemporalClass_ {
    @Id
    public static volatile Attribute<TemporalClass, String> id;
    public static volatile Attribute<TemporalClass, Date> birthDay;
}
