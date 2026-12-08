package io.github.bgizdov.firestore.mapper.it.entity;

import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.Metadata;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Metadata(SnakeAudit.class)
public class SnakeAudit_ {

    public static volatile Attribute<SnakeAudit, String> id;
    public static volatile Attribute<SnakeAudit, String> displayName;
    public static volatile Attribute<SnakeAudit, LocalDateTime> createdAt;
    public static volatile Attribute<SnakeAudit, LocalDateTime> updatedAt;
    public static volatile Attribute<SnakeAudit, BigDecimal> amount;
}
