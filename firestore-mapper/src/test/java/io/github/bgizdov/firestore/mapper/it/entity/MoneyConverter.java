package io.github.bgizdov.firestore.mapper.it.entity;

import io.github.bgizdov.firestore.mapper.convert.Converter;

/** Stores a {@link Money} as {@code "<currency>:<cents>"}, e.g. {@code "EUR:1234"}. */
public class MoneyConverter implements Converter<Money, String> {

    @Override
    public String toStored(Money value) {
        return value.currency() + ":" + value.cents();
    }

    @Override
    public Money fromStored(String stored) {
        int colon = stored.indexOf(':');
        return new Money(Long.parseLong(stored.substring(colon + 1)), stored.substring(0, colon));
    }
}
