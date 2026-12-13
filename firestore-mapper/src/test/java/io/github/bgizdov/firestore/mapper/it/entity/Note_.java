package io.github.bgizdov.firestore.mapper.it.entity;

import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.Attributes;
import io.github.bgizdov.firestore.mapper.metadata.Metadata;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Date;

@Metadata(Note.class)
public final class Note_ {

    public static final Attribute<Note, String> id = Attributes.attribute(Note.class, "id");
    public static final Attribute<Note, String> noteText = Attributes.attribute(Note.class, "noteText");
    public static final Attribute<Note, Integer> stars = Attributes.attribute(Note.class, "stars");
    public static final Attribute<Note, Date> created = Attributes.attribute(Note.class, "created");
    public static final Attribute<Note, LocalDateTime> updated = Attributes.attribute(Note.class, "updated");
    public static final Attribute<Note, Money> price = Attributes.attribute(Note.class, "price");
    public static final Attribute<Note, LocalDate> day = Attributes.attribute(Note.class, "day");

    private Note_() {
    }
}
