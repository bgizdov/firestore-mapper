package io.github.bgizdov.firestore.mapper.it.entity;

import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.Attributes;
import io.github.bgizdov.firestore.mapper.metadata.Metadata;

@Metadata(Holder.class)
public class Holder_ {

    public static final Attribute<Holder, String> id = Attributes.attribute(Holder.class, "id");
    public static final Attribute<Holder, Shape> shape = Attributes.attribute(Holder.class, "shape");
}
