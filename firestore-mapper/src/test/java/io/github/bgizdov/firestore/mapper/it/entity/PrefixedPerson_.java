package io.github.bgizdov.firestore.mapper.it.entity;

import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.Attributes;
import io.github.bgizdov.firestore.mapper.metadata.Metadata;

import java.util.Date;
import java.util.List;

@Metadata(PrefixedPerson.class)
public class PrefixedPerson_ {

    public static final Attribute<PrefixedPerson, String> personId =
            Attributes.attribute(PrefixedPerson.class, "personId");
    public static final Attribute<PrefixedPerson, String> name = Attributes.attribute(PrefixedPerson.class, "name");
    public static final Attribute<PrefixedPerson, Integer> age = Attributes.attribute(PrefixedPerson.class, "age");
    public static final Attribute<PrefixedPerson, List<String>> tags =
            Attributes.attribute(PrefixedPerson.class, "tags");
    public static final Attribute<PrefixedPerson, Date> created = Attributes.attribute(PrefixedPerson.class, "created");
    public static final Attribute<PrefixedPerson, Date> lastModified =
            Attributes.attribute(PrefixedPerson.class, "lastModified");
}
