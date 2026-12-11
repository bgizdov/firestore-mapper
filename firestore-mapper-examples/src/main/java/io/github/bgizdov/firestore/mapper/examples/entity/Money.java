package io.github.bgizdov.firestore.mapper.examples.entity;

public record Money(String currency, long cents) {

    public static Money parse(final String text) {
        final String[] parts = text.split(" ");
        return new Money(parts[0], Long.parseLong(parts[1]));
    }

    @Override
    public String toString() {
        return currency + " " + cents;
    }
}
