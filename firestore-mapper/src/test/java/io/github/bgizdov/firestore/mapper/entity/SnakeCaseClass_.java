package io.github.bgizdov.firestore.mapper.entity;

import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.MapAttribute;
import io.github.bgizdov.firestore.mapper.metadata.Metadata;

import java.util.Date;

@Metadata(SnakeCaseClass.class)
public class SnakeCaseClass_ {
    public static volatile Attribute<SnakeCaseClass, String> id;
    public static volatile Attribute<SnakeCaseClass, String> displayName;
    public static volatile MapAttribute<SnakeCaseClass, String, String> someLabels;
    public static volatile Attribute<SnakeCaseClass, Date> birthDay;
    public static volatile Attribute<SnakeCaseClass, Date> lastModified;
}
