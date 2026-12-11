package io.github.bgizdov.firestore.mapper.util;

import com.google.cloud.Timestamp;
import com.google.cloud.firestore.Blob;
import com.google.cloud.firestore.DocumentReference;
import com.google.cloud.firestore.GeoPoint;
import io.github.bgizdov.firestore.mapper.convert.Converter;
import io.github.bgizdov.firestore.mapper.entity.EntityDeclarationException;

import java.lang.reflect.Constructor;
import java.lang.reflect.GenericArrayType;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/** Resolves, validates and caches {@link Converter} classes. */
public final class ConverterRegistry {

    private static final Set<Class<?>> NATIVE_STORED_TYPES = Set.of(
            String.class, Long.class, Double.class, Boolean.class, Timestamp.class,
            Blob.class, GeoPoint.class, DocumentReference.class, Map.class, List.class);

    private static final ConcurrentMap<Class<?>, Resolved> CACHE = new ConcurrentHashMap<>();

    private record Resolved(Converter<Object, Object> instance, Class<?> javaType, Class<?> storedType) {
    }

    private ConverterRegistry() {
    }

    /** The cached instance of the converter, one per class. */
    public static Converter<Object, Object> instance(Class<? extends Converter<?, ?>> type) {
        return resolve(type).instance();
    }

    /** The Java type {@code J} of the converter. */
    public static Class<?> javaType(Class<? extends Converter<?, ?>> type) {
        return resolve(type).javaType();
    }

    /** The stored type {@code S} of the converter. */
    public static Class<?> storedType(Class<? extends Converter<?, ?>> type) {
        return resolve(type).storedType();
    }

    /**
     * Converts the built-in non-bean types to their stored form: {@code BigDecimal} to
     * {@code Double} (only when it is exactly representable) and {@code Instant} to
     * {@code Timestamp}. Any other value is returned as is.
     */
    public static Object toStoredBuiltIn(Object value) {
        if (value instanceof BigDecimal bigDecimal) {
            return bigDecimalToDouble(bigDecimal);
        } else if (value instanceof Instant instant) {
            return Timestamp.ofTimeSecondsAndNanos(instant.getEpochSecond(), instant.getNano());
        }
        return value;
    }

    private static Double bigDecimalToDouble(BigDecimal value) {
        double asDouble = value.doubleValue();
        if (!Double.isInfinite(asDouble) && !Double.isNaN(asDouble)
                && BigDecimal.valueOf(asDouble).compareTo(value) == 0) {
            return asDouble;
        }
        throw new EntityDeclarationException(
                "BigDecimal value " + value.toPlainString() + " cannot be stored exactly as a double");
    }

    private static Resolved resolve(Class<? extends Converter<?, ?>> type) {
        Resolved resolved = CACHE.get(type);
        if (resolved == null) {
            // Validation failures throw before anything is cached.
            resolved = create(type);
            Resolved existing = CACHE.putIfAbsent(type, resolved);
            if (existing != null) {
                resolved = existing;
            }
        }
        return resolved;
    }

    @SuppressWarnings("unchecked")
    private static Resolved create(Class<? extends Converter<?, ?>> type) {
        Class<?>[] args = typeArguments(type);
        Class<?> javaType = args[0];
        Class<?> storedType = args[1];
        if (!NATIVE_STORED_TYPES.contains(storedType)) {
            throw new EntityDeclarationException("Converter " + type.getName()
                    + " has stored type " + storedType.getName()
                    + ", which is not a native Firestore type (String, Long, Double, Boolean, Timestamp,"
                    + " Blob, GeoPoint, DocumentReference, Map or List)");
        }
        Converter<Object, Object> instance;
        try {
            Constructor<? extends Converter<?, ?>> constructor = type.getDeclaredConstructor();
            if (!Modifier.isPublic(constructor.getModifiers())
                    || !Modifier.isPublic(type.getModifiers())) {
                throw new EntityDeclarationException(
                        "Converter " + type.getName() + " needs a public no-argument constructor");
            }
            instance = (Converter<Object, Object>) constructor.newInstance();
        } catch (NoSuchMethodException e) {
            throw new EntityDeclarationException(
                    "Converter " + type.getName() + " needs a public no-argument constructor");
        } catch (ReflectiveOperationException e) {
            throw new EntityDeclarationException(
                    "Converter " + type.getName() + " could not be instantiated: " + e);
        }
        return new Resolved(instance, javaType, storedType);
    }

    /** Walks the class hierarchy and returns the concrete J and S of {@code Converter<J, S>}. */
    private static Class<?>[] typeArguments(Class<?> type) {
        Map<TypeVariable<?>, Type> bindings = new HashMap<>();
        Class<?> current = type;
        while (current != null && current != Object.class) {
            Class<?>[] found = fromInterfaces(current, bindings);
            if (found != null) {
                return found;
            }
            Type superType = current.getGenericSuperclass();
            if (superType instanceof ParameterizedType parameterized) {
                bind(parameterized, bindings);
            }
            current = current.getSuperclass();
        }
        throw new EntityDeclarationException("Converter " + type.getName()
                + " must declare concrete type arguments for Converter<J, S>, it is raw or generic");
    }

    private static Class<?>[] fromInterfaces(Class<?> current, Map<TypeVariable<?>, Type> bindings) {
        for (Type iface : current.getGenericInterfaces()) {
            if (iface instanceof ParameterizedType parameterized
                    && parameterized.getRawType() == Converter.class) {
                Type[] actual = parameterized.getActualTypeArguments();
                Class<?> j = rawClass(actual[0], bindings);
                Class<?> s = rawClass(actual[1], bindings);
                if (j == null || s == null) {
                    return null;
                }
                return new Class<?>[]{j, s};
            }
        }
        return null;
    }

    private static void bind(ParameterizedType parameterized, Map<TypeVariable<?>, Type> bindings) {
        TypeVariable<?>[] vars = ((Class<?>) parameterized.getRawType()).getTypeParameters();
        Type[] actual = parameterized.getActualTypeArguments();
        for (int i = 0; i < vars.length; i++) {
            bindings.put(vars[i], actual[i]);
        }
    }

    private static Class<?> rawClass(Type type, Map<TypeVariable<?>, Type> bindings) {
        if (type instanceof Class<?> clazz) {
            return clazz;
        } else if (type instanceof ParameterizedType parameterized) {
            return (Class<?>) parameterized.getRawType();
        } else if (type instanceof GenericArrayType) {
            return null;
        } else if (type instanceof TypeVariable<?> variable && bindings.containsKey(variable)) {
            return rawClass(bindings.get(variable), bindings);
        }
        return null;
    }
}
