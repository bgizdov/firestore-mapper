package io.github.bgizdov.firestore.mapper.util;

import com.google.cloud.firestore.annotation.PropertyName;
import io.github.bgizdov.firestore.mapper.entity.EntityDeclarationException;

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
 * Reads and writes records through their component accessors and canonical constructor. Stored
 * keys use the naming strategy; {@code @Convert} on a component wins over the record handling.
 * A record nested in an entity is written here; an entity record is written by {@link BeanMapper},
 * like an entity class, and read here with {@link #deserializeEntity}.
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

    /** Writes the record as a map keyed by the component names {@code strategy} gives. */
    static Map<String, Object> serialize(final Record value, final PropertyNamingStrategy strategy) {
        final RecordInfo info = info(value.getClass());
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
            result.put(strategy.translate(component.propertyName()), ClassMapper.serialize(stored, strategy));
        }
        return result;
    }

    /** Reads the record through its canonical constructor; missing keys give null or the primitive default. */
    static <R> R deserialize(final Map<String, Object> stored, final Class<R> type,
                             final NamingStrategyClassMapper.DeserializeContext context) {
        return deserialize(stored, type, context, null);
    }

    /**
     * Reads an entity record, keyed like {@link BeanMapper} writes it: by the component name under the naming
     * strategy ({@code @PropertyName} is not used). Each component named in {@code values} gets that value instead
     * of the stored one: the document id and the version, which are never read from the stored map.
     */
    static <R> R deserializeEntity(final Map<String, Object> stored, final Class<R> type,
                                   final NamingStrategyClassMapper.DeserializeContext context,
                                   final Map<String, Object> values) {
        return deserialize(stored, type, context, values);
    }

    private static <R> R deserialize(final Map<String, Object> stored, final Class<R> type,
                                     final NamingStrategyClassMapper.DeserializeContext context,
                                     final Map<String, Object> entityValues) {
        final RecordInfo info = info(type);
        final PropertyNamingStrategy strategy = context.namingStrategy;
        final Object[] arguments = new Object[info.components().length];
        for (int i = 0; i < arguments.length; i++) {
            final Component component = info.components()[i];
            if (entityValues != null && entityValues.containsKey(component.name())) {
                arguments[i] = entityValues.get(component.name());
                continue;
            }
            final String storedName = strategy.translate(entityValues != null ? component.name() : component.propertyName());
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
