package io.github.bgizdov.firestore.mapper.it.entity;

import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.MapAttribute;
import io.github.bgizdov.firestore.mapper.metadata.Metadata;

import java.util.List;

@Metadata(Parcel.class)
public class Parcel_ {

    public static volatile Attribute<Parcel, String> id;
    public static volatile Attribute<Parcel, Dimensions> size;
    public static volatile Attribute<Parcel, List<Dimensions>> boxes;
    public static volatile MapAttribute<Parcel, String, Dimensions> byRoom;
}
