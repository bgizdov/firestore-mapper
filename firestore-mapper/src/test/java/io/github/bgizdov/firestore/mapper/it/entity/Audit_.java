package io.github.bgizdov.firestore.mapper.it.entity;

import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.Metadata;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Metadata(Audit.class)
public class Audit_ {

    public static volatile Attribute<Audit, String> id;
    public static volatile Attribute<Audit, String> displayName;
    public static volatile Attribute<Audit, LocalDateTime> createdAt;
    public static volatile Attribute<Audit, LocalDateTime> updatedAt;
    public static volatile Attribute<Audit, BigDecimal> amount;
}
