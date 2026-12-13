package io.github.bgizdov.firestore.mapper.it.entity;

import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.Attributes;
import io.github.bgizdov.firestore.mapper.metadata.Metadata;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Metadata(Audit.class)
public class Audit_ {

    public static final Attribute<Audit, String> id = Attributes.attribute(Audit.class, "id");
    public static final Attribute<Audit, String> displayName = Attributes.attribute(Audit.class, "displayName");
    public static final Attribute<Audit, LocalDateTime> createdAt = Attributes.attribute(Audit.class, "createdAt");
    public static final Attribute<Audit, LocalDateTime> updatedAt = Attributes.attribute(Audit.class, "updatedAt");
    public static final Attribute<Audit, BigDecimal> amount = Attributes.attribute(Audit.class, "amount");
}
