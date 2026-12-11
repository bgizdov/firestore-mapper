package io.github.bgizdov.firestore.mapper.examples.entity;

import io.github.bgizdov.firestore.mapper.convert.Converter;

// tag::converter[]
public class MoneyConverter implements Converter<Money, String> {
    public String toStored(final Money value) {
        return value.toString();
    }

    public Money fromStored(final String stored) {
        return Money.parse(stored);
    }
}
// end::converter[]
