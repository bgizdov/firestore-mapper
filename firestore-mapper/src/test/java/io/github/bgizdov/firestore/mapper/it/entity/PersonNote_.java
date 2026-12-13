package io.github.bgizdov.firestore.mapper.it.entity;

import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.Attributes;
import io.github.bgizdov.firestore.mapper.metadata.Metadata;

@Metadata(PersonNote.class)
public final class PersonNote_ {

    public static final Attribute<PersonNote, String> id = Attributes.attribute(PersonNote.class, "id");
    public static final Attribute<PersonNote, String> personId = Attributes.attribute(PersonNote.class, "personId");
    public static final Attribute<PersonNote, String> noteText = Attributes.attribute(PersonNote.class, "noteText");

    private PersonNote_() {
    }
}
