package io.github.bgizdov.firestore.mapper.it.entity;

import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.Attributes;
import io.github.bgizdov.firestore.mapper.metadata.Metadata;

import java.time.Instant;
import java.util.Date;

@Metadata(Account.class)
public class Account_ {

    public static final Attribute<Account, String> id = Attributes.attribute(Account.class, "id");
    public static final Attribute<Account, String> owner = Attributes.attribute(Account.class, "owner");
    public static final Attribute<Account, Long> balance = Attributes.attribute(Account.class, "balance");
    public static final Attribute<Account, Instant> version = Attributes.attribute(Account.class, "version");
    public static final Attribute<Account, Date> updated = Attributes.attribute(Account.class, "updated");
}
