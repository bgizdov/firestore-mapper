package io.github.bgizdov.firestore.mapper.it.entity;

import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.Metadata;

import java.util.Date;
import java.util.List;

@Metadata(PrefixedPerson.class)
public class PrefixedPerson_ {

    public static volatile Attribute<PrefixedPerson, String> personId;
    public static volatile Attribute<PrefixedPerson, String> name;
    public static volatile Attribute<PrefixedPerson, Integer> age;
    public static volatile Attribute<PrefixedPerson, List<String>> tags;
    public static volatile Attribute<PrefixedPerson, Date> created;
    public static volatile Attribute<PrefixedPerson, Date> lastModified;
}
