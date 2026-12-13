package io.github.bgizdov.firestore.mapper.it.entity;

import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.Attributes;
import io.github.bgizdov.firestore.mapper.metadata.Metadata;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Metadata(SnakeAudit.class)
public class SnakeAudit_ {

    public static final Attribute<SnakeAudit, String> id = Attributes.attribute(SnakeAudit.class, "id");
    public static final Attribute<SnakeAudit, String> displayName =
            Attributes.attribute(SnakeAudit.class, "displayName");
    public static final Attribute<SnakeAudit, LocalDateTime> createdAt =
            Attributes.attribute(SnakeAudit.class, "createdAt");
    public static final Attribute<SnakeAudit, LocalDateTime> updatedAt =
            Attributes.attribute(SnakeAudit.class, "updatedAt");
    public static final Attribute<SnakeAudit, BigDecimal> amount = Attributes.attribute(SnakeAudit.class, "amount");
}
