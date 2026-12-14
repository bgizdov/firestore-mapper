package io.github.bgizdov.firestore.mapper.it.entity;

import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.Attributes;
import io.github.bgizdov.firestore.mapper.metadata.Metadata;

@Metadata(VersionedNote.class)
public final class VersionedNote_ {

    public static final Attribute<VersionedNote, String> id = Attributes.attribute(VersionedNote.class, "id");
    public static final Attribute<VersionedNote, String> noteText = Attributes.attribute(VersionedNote.class, "noteText");

    private VersionedNote_() {
    }
}
