package io.github.bgizdov.firestore.mapper.metadata;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Objects;

/**
 * Builds the attributes of a metadata class from the entity's declared fields. Classes written by
 * {@code firestore-mapper-processor} fill their fields with these methods in a static initializer,
 * so they need no package scan. The attributes are the same ones the package scan builds.
 */
public final class Attributes {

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
