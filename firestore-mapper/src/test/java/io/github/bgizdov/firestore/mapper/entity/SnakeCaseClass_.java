package io.github.bgizdov.firestore.mapper.entity;

import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.Attributes;
import io.github.bgizdov.firestore.mapper.metadata.MapAttribute;
import io.github.bgizdov.firestore.mapper.metadata.Metadata;

import java.util.Date;

@Metadata(SnakeCaseClass.class)
public class SnakeCaseClass_ {
    public static final Attribute<SnakeCaseClass, String> id = Attributes.attribute(SnakeCaseClass.class, "id");
    public static final Attribute<SnakeCaseClass, String> displayName =
            Attributes.attribute(SnakeCaseClass.class, "displayName");
    public static final MapAttribute<SnakeCaseClass, String, String> someLabels =
            Attributes.mapAttribute(SnakeCaseClass.class, "someLabels");
    public static final Attribute<SnakeCaseClass, Date> birthDay =
            Attributes.attribute(SnakeCaseClass.class, "birthDay");
    public static final Attribute<SnakeCaseClass, Date> lastModified =
            Attributes.attribute(SnakeCaseClass.class, "lastModified");
}
