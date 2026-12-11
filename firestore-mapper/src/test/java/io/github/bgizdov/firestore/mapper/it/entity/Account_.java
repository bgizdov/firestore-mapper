package io.github.bgizdov.firestore.mapper.it.entity;

import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.Metadata;

import java.time.Instant;
import java.util.Date;

@Metadata(Account.class)
public class Account_ {

    public static volatile Attribute<Account, String> id;
    public static volatile Attribute<Account, String> owner;
    public static volatile Attribute<Account, Long> balance;
    public static volatile Attribute<Account, Instant> version;
    public static volatile Attribute<Account, Date> updated;
}
