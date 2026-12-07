package io.github.bgizdov.firestore.mapper.it.entity;

import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.Metadata;

@Metadata(Holder.class)
public class Holder_ {

    public static volatile Attribute<Holder, String> id;
    public static volatile Attribute<Holder, Shape> shape;
}
