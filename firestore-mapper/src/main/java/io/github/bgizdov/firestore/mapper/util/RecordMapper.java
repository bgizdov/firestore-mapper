package io.github.bgizdov.firestore.mapper.util;

import com.google.cloud.firestore.annotation.PropertyName;
import io.github.bgizdov.firestore.mapper.entity.EntityDeclarationException;
import io.github.bgizdov.firestore.mapper.provider.firestore.EntityHelper;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.stream.Collectors;

/**
 * Maps records used as nested values: written from the component accessors, read through the
 * canonical constructor. Stored keys use the naming strategy; {@code @Convert} on a component
 * wins over the record handling. Records are values only, they are never entities.
 */
final class RecordMapper {

    private static final ConcurrentMap<Class<?>, RecordInfo> INFOS = new ConcurrentHashMap<>();

    private RecordMapper() {
    }

    private record Component(String name, String propertyName, Type type, Class<?> rawType,
                             Method accessor, ConvertedField converted) {
    }

    private record RecordInfo(Class<?> type, Component[] components, Constructor<?> constructor) {
    }

    /** Writes the record as a map keyed by stored component names. */
    static Map<String, Object> serialize(final Record value) {
        final RecordInfo info = info(value.getClass());
        final PropertyNamingStrategy strategy = EntityHelper.INSTANCE.getPropertyNamingStrategy();
        final Map<String, Object> result = new LinkedHashMap<>();
        for (Component component : info.components()) {
            final Object componentValue;
            try {
                componentValue = component.accessor().invoke(value);
            } catch (IllegalAccessException | InvocationTargetException e) {
                throw new IllegalStateException("Could not read component " + component.name()
                        + " of record " + info.type().getName(), e);
            }
            final Object stored = component.converted() != null
                    ? component.converted().toStored(componentValue)
                    : componentValue;
            result.put(strategy.translate(component.propertyName()), ClassMapper.serialize(stored));
        }
        return result;
    }

    /** Reads the record through its canonical constructor; missing keys give null or the primitive default. */
    static <R> R deserialize(final Map<String, Object> stored, final Class<R> type,
                             final NamingStrategyClassMapper.DeserializeContext context) {
        final RecordInfo info = info(type);
        final PropertyNamingStrategy strategy = EntityHelper.INSTANCE.getPropertyNamingStrategy();
        final Object[] arguments = new Object[info.components().length];
        for (int i = 0; i < arguments.length; i++) {
            final Component component = info.components()[i];
            final String storedName = strategy.translate(component.propertyName());
            final NamingStrategyClassMapper.DeserializeContext childContext =
                    context.newInstanceWithErrorPath(context.errorPath.child(storedName));
            final Object raw = stored.get(storedName);
            Object value;
            try {
                if (component.converted() != null) {
                    value = component.converted().fromStored(raw);
                } else if (raw != null && component.type() instanceof TypeVariable) {
                    throw new IllegalArgumentException("component of type variable "
                            + component.type().getTypeName() + " cannot be read");
                } else {
                    value = NamingStrategyClassMapper.deserializeValue(raw, component.type(), childContext);
                }
            } catch (RuntimeException e) {
                throw NamingStrategyClassMapper.deserializeError(childContext.errorPath,
                        "Could not read component " + component.name() + " of record " + type.getName()
                                + ": " + stripPrefix(e.getMessage()), e);
            }
            if (value == null && component.rawType().isPrimitive()) {
                value = primitiveDefault(component.rawType());
            }
            arguments[i] = value;
        }
        try {
            return type.cast(info.constructor().newInstance(arguments));
        } catch (InvocationTargetException e) {
            throw NamingStrategyClassMapper.deserializeError(context.errorPath,
                    "Could not construct record " + type.getName() + " from components "
                            + componentNames(info) + ": " + e.getCause(), e.getCause());
        } catch (InstantiationException | IllegalAccessException | IllegalArgumentException e) {
            throw NamingStrategyClassMapper.deserializeError(context.errorPath,
                    "Could not construct record " + type.getName() + " from components "
                            + componentNames(info) + ": " + e, e);
        }
    }

    private static String stripPrefix(final String message) {
        final String prefix = "Could not deserialize object. ";
        return message != null && message.startsWith(prefix) ? message.substring(prefix.length()) : message;
    }

    private static String componentNames(final RecordInfo info) {
        return Arrays.stream(info.components()).map(Component::name).collect(Collectors.joining(", ", "(", ")"));
    }

    private static RecordInfo info(final Class<?> type) {
        return INFOS.computeIfAbsent(type, RecordMapper::buildInfo);
    }

    private static RecordInfo buildInfo(final Class<?> type) {
        final RecordComponent[] recordComponents = type.getRecordComponents();
        final Component[] components = new Component[recordComponents.length];
        final Class<?>[] parameterTypes = new Class<?>[recordComponents.length];
        for (int i = 0; i < components.length; i++) {
            final RecordComponent rc = recordComponents[i];
            final Method accessor = rc.getAccessor();
            accessor.setAccessible(true);
            final java.lang.reflect.Field field;
            try {
                field = type.getDeclaredField(rc.getName());
            } catch (NoSuchFieldException e) {
                throw new EntityDeclarationException("Record " + type.getName() + " has no field for component "
                        + rc.getName());
            }
            final PropertyName renamed = field.getAnnotation(PropertyName.class);
            components[i] = new Component(rc.getName(), renamed != null ? renamed.value() : rc.getName(),
                    rc.getGenericType(), rc.getType(), accessor, ConvertedField.of(type, field));
            parameterTypes[i] = rc.getType();
        }
        try {
            final Constructor<?> constructor = type.getDeclaredConstructor(parameterTypes);
            constructor.setAccessible(true);
            return new RecordInfo(type, components, constructor);
        } catch (NoSuchMethodException e) {
            throw new EntityDeclarationException("Record " + type.getName() + " has no canonical constructor");
        }
    }

    private static Object primitiveDefault(final Class<?> type) {
        if (type == boolean.class) {
            return false;
        } else if (type == char.class) {
            return '\0';
        } else if (type == byte.class) {
            return (byte) 0;
        } else if (type == short.class) {
            return (short) 0;
        } else if (type == int.class) {
            return 0;
        } else if (type == long.class) {
            return 0L;
        } else if (type == float.class) {
            return 0f;
        }
        return 0d;
    }
}
