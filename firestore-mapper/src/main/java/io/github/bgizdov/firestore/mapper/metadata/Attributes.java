package io.github.bgizdov.firestore.mapper.metadata;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Objects;

/**
 * Builds the attributes of a metadata class from the entity's declared fields. Classes written by
 * {@code firestore-mapper-processor} fill their fields with these methods in a static initializer,
 * so they need no package scan. Hand-written metadata classes fill their fields the same way.
 */
public final class Attributes {

    private static final String NULL_ATTRIBUTE =
            "metadata attribute is null; is the metadata class filled with Attributes? See docs/entities.md";

    private Attributes() {
    }

    /**
     * Returns the attribute for a field declared on {@code entity} (not inherited, not static).
     *
     * @throws MetadataException if the entity declares no such field
     */
    public static <T, X> Attribute<T, X> attribute(final Class<T> entity, final String field) {
        return new AttributeImpl<>(declaredField(entity, field));
    }

    /**
     * Returns the map attribute for a {@code Map} field declared on {@code entity} (not inherited, not static).
     *
     * @throws MetadataException if the entity declares no such field
     */
    public static <T, K, V> MapAttribute<T, K, V> mapAttribute(final Class<T> entity, final String field) {
        return new MapAttributeImpl<>(declaredField(entity, field));
    }

    /**
     * Returns the attribute, or throws a {@link NullPointerException} that says what a null attribute means: the
     * metadata class was never filled. Used by the library on every attribute it is given; not meant for callers.
     */
    public static <A> A requireFilled(final A attribute) {
        if (attribute == null) {
            throw new NullPointerException(NULL_ATTRIBUTE);
        }
        return attribute;
    }

    private static Field declaredField(final Class<?> entity, final String name) {
        Objects.requireNonNull(entity, "entity");
        Objects.requireNonNull(name, "field");
        for (Field field : entity.getDeclaredFields()) {
            if (field.getName().equals(name) && !Modifier.isStatic(field.getModifiers())) {
                return field;
            }
        }
        throw new MetadataException("field " + name + " is not declared on entity " + entity.getName());
    }
}
