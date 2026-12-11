package io.github.bgizdov.firestore.mapper.util;

import io.github.bgizdov.firestore.mapper.convert.Convert;
import io.github.bgizdov.firestore.mapper.convert.Converter;
import io.github.bgizdov.firestore.mapper.entity.EntityDeclarationException;
import io.github.bgizdov.firestore.mapper.entity.Temporal;

import java.lang.reflect.Field;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A field carrying {@link Convert}: its validated converter and how it applies to the field
 * (to the whole value, per list element or per map value).
 */
final class ConvertedField {

    private enum Mode { VALUE, LIST, MAP }

    private final Converter<Object, Object> converter;
    private final Mode mode;

    private ConvertedField(Converter<Object, Object> converter, Mode mode) {
        this.converter = converter;
        this.mode = mode;
    }

    /**
     * Builds the converted field for {@code field}, or returns {@code null} when it has no
     * {@link Convert}.
     *
     * @throws EntityDeclarationException naming the class and field when the declaration is invalid
     */
    static ConvertedField of(final Class<?> owner, final Field field) {
        final Convert annotation = field.getAnnotation(Convert.class);
        if (annotation == null) {
            return null;
        }
        final String where = "@Convert on field " + field.getName() + " of class " + owner.getName();
        if (field.isAnnotationPresent(Temporal.class)) {
            throw new EntityDeclarationException(where + " cannot be combined with @Temporal");
        }
        final Converter<Object, Object> converter;
        final Class<?> javaType;
        try {
            converter = ConverterRegistry.instance(annotation.value());
            javaType = ConverterRegistry.javaType(annotation.value());
        } catch (EntityDeclarationException e) {
            throw new EntityDeclarationException(where + ": " + e.getMessage());
        }

        final Class<?> fieldType = box(field.getType());
        final Class<?> target;
        final Mode mode;
        if (fieldType == javaType) {
            mode = Mode.VALUE;
            target = fieldType;
        } else if (List.class.isAssignableFrom(fieldType)) {
            mode = Mode.LIST;
            target = typeArgument(field.getGenericType(), 0);
        } else if (Map.class.isAssignableFrom(fieldType)) {
            mode = Mode.MAP;
            target = typeArgument(field.getGenericType(), 1);
        } else {
            mode = Mode.VALUE;
            target = fieldType;
        }
        if (target != javaType) {
            throw new EntityDeclarationException(where + ": converter " + annotation.value().getName()
                    + " converts " + javaType.getName() + " but the "
                    + (mode == Mode.VALUE ? "field type" : mode == Mode.LIST ? "list element type" : "map value type")
                    + " is " + (target == null ? "unresolved" : target.getName()));
        }
        return new ConvertedField(converter, mode);
    }

    /** Finds the field with the given name on the class or its superclasses, or {@code null}. */
    static Field findField(final Class<?> clazz, final String name) {
        Class<?> current = clazz;
        while (current != null && current != Object.class) {
            try {
                return current.getDeclaredField(name);
            } catch (NoSuchFieldException e) {
                current = current.getSuperclass();
            }
        }
        return null;
    }

    Converter<Object, Object> converter() {
        return converter;
    }

    /** Java value to stored value; null (and null elements) bypass the converter. */
    Object toStored(final Object value) {
        if (value == null) {
            return null;
        }
        switch (mode) {
            case LIST:
                final List<Object> list = new ArrayList<>();
                for (Object element : (Iterable<?>) value) {
                    list.add(toStoredElement(element));
                }
                return list;
            case MAP:
                final Map<Object, Object> map = new LinkedHashMap<>();
                for (Map.Entry<?, ?> entry : ((Map<?, ?>) value).entrySet()) {
                    map.put(entry.getKey(), toStoredElement(entry.getValue()));
                }
                return map;
            default:
                return converter.toStored(value);
        }
    }

    /** Converts a single list element or map value; null bypasses the converter. */
    Object toStoredElement(final Object element) {
        return element == null ? null : converter.toStored(element);
    }

    /** Stored value to Java value; null (and null elements) bypass the converter. */
    Object fromStored(final Object stored) {
        if (stored == null) {
            return null;
        }
        switch (mode) {
            case LIST:
                if (!(stored instanceof List)) {
                    throw new IllegalArgumentException("Expected a list but found " + stored.getClass().getName());
                }
                final List<Object> list = new ArrayList<>();
                for (Object element : (List<?>) stored) {
                    list.add(element == null ? null : converter.fromStored(element));
                }
                return list;
            case MAP:
                if (!(stored instanceof Map)) {
                    throw new IllegalArgumentException("Expected a map but found " + stored.getClass().getName());
                }
                final Map<Object, Object> map = new LinkedHashMap<>();
                for (Map.Entry<?, ?> entry : ((Map<?, ?>) stored).entrySet()) {
                    map.put(entry.getKey(), entry.getValue() == null ? null : converter.fromStored(entry.getValue()));
                }
                return map;
            default:
                return converter.fromStored(stored);
        }
    }

    private static Class<?> typeArgument(final Type type, final int index) {
        if (type instanceof ParameterizedType parameterized) {
            final Type[] args = parameterized.getActualTypeArguments();
            if (index < args.length) {
                if (args[index] instanceof Class<?> clazz) {
                    return clazz;
                } else if (args[index] instanceof ParameterizedType nested
                        && nested.getRawType() instanceof Class<?> raw) {
                    return raw;
                }
            }
        }
        return null;
    }

    private static Class<?> box(final Class<?> type) {
        if (!type.isPrimitive()) {
            return type;
        } else if (type == int.class) {
            return Integer.class;
        } else if (type == long.class) {
            return Long.class;
        } else if (type == double.class) {
            return Double.class;
        } else if (type == boolean.class) {
            return Boolean.class;
        } else if (type == float.class) {
            return Float.class;
        } else if (type == short.class) {
            return Short.class;
        } else if (type == byte.class) {
            return Byte.class;
        }
        return Character.class;
    }
}
