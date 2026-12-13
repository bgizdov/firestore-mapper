package io.github.bgizdov.firestore.mapper.examples.entity;

import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.Attributes;
import io.github.bgizdov.firestore.mapper.metadata.Metadata;

import java.time.Instant;

@Metadata(Account.class)
public final class Account_ {

    public static final Attribute<Account, String> accountId = Attributes.attribute(Account.class, "accountId");
    public static final Attribute<Account, Long> balance = Attributes.attribute(Account.class, "balance");
    public static final Attribute<Account, Instant> version = Attributes.attribute(Account.class, "version");
}
