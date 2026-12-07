package in.kuros.jfirebase.it.entity;

import in.kuros.jfirebase.metadata.Attribute;
import in.kuros.jfirebase.metadata.Metadata;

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
