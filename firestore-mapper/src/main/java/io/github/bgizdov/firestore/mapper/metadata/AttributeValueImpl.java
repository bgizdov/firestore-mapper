package io.github.bgizdov.firestore.mapper.metadata;

import lombok.Data;

@Data
public class AttributeValueImpl<T, V> implements AttributeValue<T, V> {

    private final Attribute<T, V> attribute;
    private final Value value;

    private AttributeValueImpl(final Attribute<T, V> attribute, final Value value) {
        this.attribute = Attributes.requireFilled(attribute);
        this.value = value;
    }

    public static <T, V> AttributeValueImpl<T, V> of(final Attribute<T, V> attribute, final Value value) {
        return new AttributeValueImpl<>(attribute, value);
    }

    @Override
    public Attribute<T, V> getAttribute() {
        return attribute;
    }

    @Override
    public Value getAttributeValue() {
        return value;
    }
}
