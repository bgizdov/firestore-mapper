package io.github.bgizdov.firestore.mapper.examples.entity;

import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.Metadata;

import java.time.Instant;

@Metadata(Account.class)
public class Account_ {

    public static volatile Attribute<Account, String> accountId;
    public static volatile Attribute<Account, Long> balance;
    public static volatile Attribute<Account, Instant> version;
}
