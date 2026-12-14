package io.github.bgizdov.firestore.mapper.it.entity;

import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.Attributes;
import io.github.bgizdov.firestore.mapper.metadata.MapAttribute;
import io.github.bgizdov.firestore.mapper.metadata.Metadata;

import java.util.List;

@Metadata(Parcel.class)
public class Parcel_ {

    public static final Attribute<Parcel, String> id = Attributes.attribute(Parcel.class, "id");
    public static final Attribute<Parcel, Dimensions> size = Attributes.attribute(Parcel.class, "size");
    public static final Attribute<Parcel, List<Dimensions>> boxes = Attributes.attribute(Parcel.class, "boxes");
    public static final MapAttribute<Parcel, String, Dimensions> byRoom =
            Attributes.mapAttribute(Parcel.class, "byRoom");
}
