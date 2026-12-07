package in.kuros.jfirebase.it.entity;

import in.kuros.jfirebase.metadata.Attribute;
import in.kuros.jfirebase.metadata.Metadata;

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
