package io.github.bgizdov.firestore.mapper.it.entity;

import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.Attributes;
import io.github.bgizdov.firestore.mapper.metadata.Metadata;

import java.util.Date;
import java.util.List;

@Metadata(Person.class)
public class Person_ {

    public static final Attribute<Person, String> personId = Attributes.attribute(Person.class, "personId");
    public static final Attribute<Person, String> name = Attributes.attribute(Person.class, "name");
    public static final Attribute<Person, Integer> age = Attributes.attribute(Person.class, "age");
    public static final Attribute<Person, List<String>> tags = Attributes.attribute(Person.class, "tags");
    public static final Attribute<Person, Date> created = Attributes.attribute(Person.class, "created");
    public static final Attribute<Person, Date> lastModified = Attributes.attribute(Person.class, "lastModified");
}
