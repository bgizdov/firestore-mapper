package io.github.bgizdov.firestore.mapper.util;

import com.google.cloud.firestore.FieldValue;
import com.google.cloud.firestore.annotation.Exclude;
import io.github.bgizdov.firestore.mapper.convert.Convert;
import io.github.bgizdov.firestore.mapper.convert.Converter;
import io.github.bgizdov.firestore.mapper.entity.CreateTime;
import io.github.bgizdov.firestore.mapper.entity.Entity;
import io.github.bgizdov.firestore.mapper.entity.EntityDeclarationException;
import io.github.bgizdov.firestore.mapper.entity.Id;
import io.github.bgizdov.firestore.mapper.entity.IdReference;
import io.github.bgizdov.firestore.mapper.entity.IdReference.DEFAULT;
import io.github.bgizdov.firestore.mapper.entity.Parent;
import io.github.bgizdov.firestore.mapper.entity.Temporal;
import io.github.bgizdov.firestore.mapper.entity.TemporalType;
import io.github.bgizdov.firestore.mapper.entity.Transient;
import io.github.bgizdov.firestore.mapper.entity.UpdateTime;
import io.github.bgizdov.firestore.mapper.entity.Version;
import com.google.cloud.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.SneakyThrows;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Getter
public class BeanMapper<T> {

    private final Class<T> clazz;
    private final Entity entity;
    private final String id;
    private final Map<String, Parent> parent;
    private final Constructor<T> constructor;
    // Case insensitive mapping of properties to their case sensitive versions
    private final Map<String, String> properties;
    private final Map<String, Method> getters;
    private final Map<String, Method> setters;
    private final Map<String, Field> fields;
    private final Set<String> transients;
    private final Map<String, Temporal> temporals;
    private final Map<String, ConvertedField> converters;
    private final String createTime;
    private final String updateTime;
    private final String version;
    private final Map<String, IdReference> idReferences;
    /** Whether the class is a record: read through its accessors, never changed, copied by {@link #with}. */
    private final boolean record;
    /** The component names of a record, in canonical-constructor order; empty for a class. */
    @Getter(AccessLevel.NONE)
    private final List<String> components;

    @SneakyThrows
    public BeanMapper(final Class<T> clazz) {
        this.clazz = clazz;
        this.entity = clazz.getAnnotation(Entity.class);
        this.record = clazz.isRecord();
        this.properties = new HashMap<>();
        this.getters = new HashMap<>();
        this.setters = new HashMap<>();
        this.fields = new HashMap<>();
        this.idReferences = new HashMap<>();
        this.parent = new HashMap<>();
        this.temporals = new HashMap<>();
        this.converters = new HashMap<>();
        this.transients = new HashSet<>();

        final Markers markers = new Markers();
        if (record) {
            this.constructor = canonicalConstructor(clazz);
            this.components = new ArrayList<>();
            for (RecordComponent component : clazz.getRecordComponents()) {
                // the accessor is the getter; the component's field carries the annotations
                final String propertyName = component.getName();
                addProperty(propertyName);
                components.add(propertyName);
                final Method accessor = component.getAccessor();
                accessor.setAccessible(true);
                getters.put(propertyName, accessor);
                final Field field = clazz.getDeclaredField(propertyName);
                field.setAccessible(true);
                fields.put(propertyName, field);
                inspect(propertyName, field, markers);
            }
        } else {
            this.constructor = noArgConstructor(clazz);
            this.components = List.of();
            for (Method method : clazz.getMethods()) {
                if (shouldIncludeGetter(method)) {
                    String propertyName = propertyName(method);
                    addProperty(propertyName);
                    method.setAccessible(true);
                    if (getters.containsKey(propertyName)) {
                        throw new RuntimeException(
                                "Found conflicting getters for name "
                                        + method.getName()
                                        + " on class "
                                        + clazz.getName());
                    }
                    getters.put(propertyName, method);

                    final Field declaredField = findDeclaredField(clazz, propertyName);
                    if (declaredField == null) {
                        // getter-only property (no backing field in the hierarchy): nothing to inspect
                        continue;
                    }
                    declaredField.setAccessible(true);
                    inspect(propertyName, declaredField, markers);
                }
            }
        }

        this.id = markers.id;
        this.createTime = markers.createTime;
        this.updateTime = markers.updateTime;
        this.version = findVersion(clazz);

        if (!record) {
            addSettersAndFields(clazz);
        }
    }

    /** The {@code @Id}, {@code @CreateTime} and {@code @UpdateTime} properties found so far. */
    private static final class Markers {
        private String id;
        private String createTime;
        private String updateTime;
    }

    /**
     * Reads the annotations of the field behind a property: {@code @Transient}, {@code @Id}, {@code @Parent},
     * {@code @CreateTime}, {@code @UpdateTime}, {@code @IdReference}, {@code @Convert} and {@code @Temporal}.
     * The same for a class's field and a record component's field.
     */
    private void inspect(final String propertyName, final Field declaredField, final Markers markers) {
        if (declaredField.isAnnotationPresent(Transient.class) || Modifier.isTransient(declaredField.getModifiers())) {
            transients.add(propertyName);
        }
        if (markers.id != null && declaredField.isAnnotationPresent(Id.class)) {
            throw new EntityDeclarationException("Multiple @Id mapping found or class: " + clazz.getName());
        } else if (declaredField.isAnnotationPresent(Id.class)) {
            markers.id = propertyName;
        }

        if (!parent.isEmpty() && declaredField.isAnnotationPresent(Parent.class)) {
            throw new EntityDeclarationException("Multiple @Parent mapping found or class: " + clazz.getName());
        } else if (declaredField.isAnnotationPresent(Parent.class)) {
            final Parent annotation = declaredField.getAnnotation(Parent.class);
            if (annotation.value() == DEFAULT.class && annotation.collection().isEmpty()) {
                throw new EntityDeclarationException("Parent is missing either value/collection for field: " + propertyName);
            }
            parent.put(propertyName, annotation);
        }

        if (markers.createTime != null && declaredField.isAnnotationPresent(CreateTime.class)) {
            throw new EntityDeclarationException("Multiple @CreateTime mapping found or class: " + clazz.getName());
        } else if (declaredField.isAnnotationPresent(CreateTime.class)) {
            fields.put(propertyName, declaredField);
            markers.createTime = propertyName;
        }

        if (markers.updateTime != null && declaredField.isAnnotationPresent(UpdateTime.class)) {
            throw new EntityDeclarationException("Multiple @UpdateTime mapping found or class: " + clazz.getName());
        } else if (declaredField.isAnnotationPresent(UpdateTime.class)) {
            fields.put(propertyName, declaredField);
            markers.updateTime = propertyName;
        }

        if (declaredField.isAnnotationPresent(IdReference.class)) {
            final IdReference annotation = declaredField.getAnnotation(IdReference.class);
            if (annotation.value() == DEFAULT.class && annotation.collection().isEmpty()) {
                throw new EntityDeclarationException("Parent is missing either value/collection for field: " + propertyName);
            }
            idReferences.put(propertyName, annotation);
        }

        final ConvertedField convertedField = ConvertedField.of(clazz, declaredField);
        if (convertedField != null) {
            converters.put(propertyName, convertedField);
        }

        final Class<?> type = declaredField.getType();
        if (declaredField.isAnnotationPresent(Temporal.class)
                && (type == Date.class || type == LocalDate.class || type == LocalDateTime.class)) {
            temporals.put(propertyName, declaredField.getAnnotation(Temporal.class));
        }
    }

    /** The no-argument constructor, or null: a class without one only fails when it is read. */
    private static <T> Constructor<T> noArgConstructor(final Class<T> clazz) {
        try {
            final Constructor<T> constructor = clazz.getDeclaredConstructor();
            constructor.setAccessible(true);
            return constructor;
        } catch (NoSuchMethodException e) {
            return null;
        }
    }

    /** The canonical constructor of a record: one parameter per component, in component order. */
    private static <T> Constructor<T> canonicalConstructor(final Class<T> clazz) throws NoSuchMethodException {
        final Class<?>[] types = Arrays.stream(clazz.getRecordComponents())
                .map(RecordComponent::getType).toArray(Class<?>[]::new);
        final Constructor<T> constructor = clazz.getDeclaredConstructor(types);
        constructor.setAccessible(true);
        return constructor;
    }

    /** Adds the setters, and the fields behind the properties, of the class and its superclasses. */
    private void addSettersAndFields(final Class<T> clazz) {
        Class<? super T> currentClass = clazz;
        do {
            // Add any setters
            for (Method method : currentClass.getDeclaredMethods()) {
                if (shouldIncludeSetter(method)) {
                    String propertyName = propertyName(method);
                    String existingPropertyName = properties.get(propertyName.toLowerCase(Locale.US));
                    if (existingPropertyName != null) {
                        if (!existingPropertyName.equals(propertyName)) {
                            throw new RuntimeException(
                                    "Found setter on "
                                            + currentClass.getName()
                                            + " with invalid case-sensitive name: "
                                            + method.getName());
                        } else {
                            Method existingSetter = setters.get(propertyName);
                            if (existingSetter == null) {
                                method.setAccessible(true);
                                setters.put(propertyName, method);
                            }
                        }
                    }
                }
            }

            for (Field field : currentClass.getDeclaredFields()) {
                String propertyName = propertyName(field);

                // Case sensitivity is checked at deserialization time
                // Fields are only added if they don't exist on a subclass
                if (properties.containsKey(propertyName.toLowerCase(Locale.US))
                        && !fields.containsKey(propertyName)) {
                    field.setAccessible(true);
                    fields.put(propertyName, field);
                }
            }

            // Traverse class hierarchy until we reach java.lang.Object which contains a bunch
            // of fields/getters we don't want to serialize
            currentClass = currentClass.getSuperclass();
        } while (currentClass != null && !currentClass.equals(Object.class));
    }

    /**
     * Finds the field with the given name on the class or any of its superclasses (most derived wins).
     *
     * @return the field, or {@code null} when no class in the hierarchy declares it
     */
    private static Field findDeclaredField(Class<?> clazz, String propertyName) {
        Class<?> current = clazz;
        while (current != null && current != Object.class) {
            try {
                return current.getDeclaredField(propertyName);
            } catch (NoSuchFieldException e) {
                current = current.getSuperclass();
            }
        }
        return null;
    }

    public Optional<String> getId() {
        return Optional.ofNullable(id);
    }

    public Optional<String> getCreateTime() {
        return Optional.ofNullable(createTime);
    }

    public Optional<String> getUpdateTime() {
        return Optional.ofNullable(updateTime);
    }

    /** The Java name of the {@code @Version} property, if the class declares one. */
    public Optional<String> getVersion() {
        return Optional.ofNullable(version);
    }

    /** The {@code @Version} of {@code object} as a {@code Timestamp}; empty without a version field or value. */
    public Optional<Timestamp> getVersionValue(final T object) {
        if (this.version == null) {
            return Optional.empty();
        }
        final Object value = getValue(object, this.version);
        if (value instanceof Instant) {
            final Instant instant = (Instant) value;
            return Optional.of(Timestamp.ofTimeSecondsAndNanos(instant.getEpochSecond(), instant.getNano()));
        }
        return Optional.ofNullable((Timestamp) value);
    }

    /**
     * Sets the {@code @Version} property of {@code object}, if the class has one, to {@code version},
     * converted to an {@code Instant} when the field is one.
     */
    public void setVersion(final T object, final Timestamp version) {
        requireMutable(clazz);
        if (this.version == null) {
            return;
        }
        setValue(object, this.version, versionValue(version));
    }

    /**
     * {@code version} as a value of the {@code @Version} field: an {@code Instant} when the field is one, else the
     * {@code Timestamp} itself.
     *
     * @throws IllegalStateException if the class has no {@code @Version} field
     */
    public Object versionValue(final Timestamp version) {
        if (this.version == null) {
            throw new IllegalStateException(clazz.getName() + " has no @Version field");
        }
        return fields.get(this.version).getType() == Instant.class
                ? Instant.ofEpochSecond(version.getSeconds(), version.getNanos())
                : version;
    }

    /**
     * Gives {@code object} the property values in {@code values} (Java names to values of the property types). A
     * class is changed in place and returned. A record cannot be changed: a new instance is built through the
     * canonical constructor, with the other components copied from {@code object}, and {@code object} stays as it is.
     *
     * @throws EntityDeclarationException if a name is not a property
     */
    public T with(final T object, final Map<String, ?> values) {
        if (!record) {
            values.forEach((property, value) -> setValue(object, property, value));
            return object;
        }
        for (String property : values.keySet()) {
            if (!getters.containsKey(property)) {
                throw new EntityDeclarationException("No component " + property + " found on record " + clazz.getName());
            }
        }
        final Object[] arguments = new Object[components.size()];
        for (int i = 0; i < arguments.length; i++) {
            final String component = components.get(i);
            arguments[i] = values.containsKey(component) ? values.get(component) : getValue(object, component);
        }
        try {
            return constructor.newInstance(arguments);
        } catch (InvocationTargetException e) {
            throw new IllegalStateException("Could not construct record " + clazz.getName() + ": " + e.getCause(), e.getCause());
        } catch (InstantiationException | IllegalAccessException | IllegalArgumentException e) {
            throw new IllegalStateException("Could not construct record " + clazz.getName() + ": " + e, e);
        }
    }

    /**
     * Rejects a record where an entity would be changed in place.
     *
     * @throws UnsupportedOperationException if {@code type} is a record
     */
    public static void requireMutable(final Class<?> type) {
        if (type.isRecord()) {
            throw new UnsupportedOperationException("record entities are immutable");
        }
    }

    /**
     * Rejects the {@code @Version} property where a stored field is needed, such as a filter, an ordering
     * or an aggregation: it is never stored, so it would silently match nothing.
     *
     * @throws IllegalArgumentException if the property is the {@code @Version} of this class
     */
    public void requireNotVersion(final String property) {
        if (property.equals(version)) {
            throw new IllegalArgumentException(
                    property + " is the @Version of " + clazz.getSimpleName() + " and is not stored");
        }
    }

    /**
     * Finds and validates the single {@code @Version} field of the class hierarchy. The field is
     * registered in {@link #fields} so it can be set even when it has no getter or setter.
     */
    private String findVersion(final Class<?> type) {
        Field found = null;
        for (Class<?> current = type; current != null && current != Object.class; current = current.getSuperclass()) {
            for (Field field : current.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) || !field.isAnnotationPresent(Version.class)) {
                    continue;
                }
                final String where = "@Version on field " + field.getName() + " of class " + type.getName();
                if (found != null) {
                    throw new EntityDeclarationException(where + ": multiple @Version fields found");
                }
                if (field.getType() != Instant.class && field.getType() != Timestamp.class) {
                    throw new EntityDeclarationException(where + " must be java.time.Instant or com.google.cloud.Timestamp, found "
                            + field.getType().getName());
                }
                for (Class<? extends java.lang.annotation.Annotation> other : java.util.List.of(UpdateTime.class, CreateTime.class, Id.class, Convert.class)) {
                    if (field.isAnnotationPresent(other)) {
                        throw new EntityDeclarationException(where + " cannot be combined with @" + other.getSimpleName());
                    }
                }
                found = field;
            }
        }
        if (found == null) {
            return null;
        }
        found.setAccessible(true);
        fields.putIfAbsent(found.getName(), found);
        return found.getName();
    }

    private void addProperty(String property) {
        String oldValue = properties.put(property.toLowerCase(Locale.US), property);
        if (oldValue != null && !property.equals(oldValue)) {
            throw new RuntimeException(
                    "Found two getters or fields with conflicting case "
                            + "sensitivity for property: "
                            + property.toLowerCase(Locale.US));
        }
    }

    /**
     * Writes {@code object} as a map of stored names to stored values; names and nested values use
     * {@code namingStrategy}.
     */
    public Map<String, Object> serialize(final T object, final PropertyNamingStrategy namingStrategy) {
        if (!clazz.isAssignableFrom(object.getClass())) {
            throw new IllegalArgumentException(
                    "Can't serialize object of class "
                            + object.getClass()
                            + " with BeanMapper for class "
                            + clazz);
        }
        Map<String, Object> result = new HashMap<>();
        for (String property : properties.values()) {

            if (transients.contains(property) || property.equals(version)) {
                continue;
            }

            Object propertyValue;
            if (getters.containsKey(property)) {
                Method getter = getters.get(property);
                try {
                    propertyValue = getter.invoke(object);
                } catch (IllegalAccessException | InvocationTargetException e) {
                    throw new RuntimeException(e);
                }
            } else {
                // Must be a field
                Field field = fields.get(property);
                if (field == null) {
                    throw new IllegalStateException("Bean property without field or getter: " + property);
                }
                try {
                    propertyValue = field.get(object);
                } catch (IllegalAccessException e) {
                    throw new RuntimeException(e);
                }
            }

            Object serializedValue = toStoredValue(property, propertyValue, namingStrategy);
            String fieldName = namingStrategy.translate(property);
            result.put(fieldName, serializedValue);
        }
        return result;
    }

    /**
     * Whether {@code property} (a Java name) is a stored property: it exists, is not transient and
     * is not the {@code @Version} property (metadata, never stored).
     */
    public boolean hasProperty(final String property) {
        return properties.containsValue(property) && !transients.contains(property) && !property.equals(version);
    }

    /**
     * The stored name of a property under {@code namingStrategy}, the name
     * {@link #serialize(Object, PropertyNamingStrategy)} writes it under.
     */
    public String storedName(final String property, final PropertyNamingStrategy namingStrategy) {
        return namingStrategy.translate(property);
    }

    /**
     * Converts a property value to its stored form: the property's {@code @Convert} converter when
     * it has one (per element for a list, per value for a map), otherwise the temporal conversion,
     * then {@link ClassMapper#serialize(Object, PropertyNamingStrategy)}.
     */
    public Object toStoredValue(final String property, final Object value, final PropertyNamingStrategy namingStrategy) {
        final ConvertedField converted = converters.get(property);
        if (converted != null) {
            return ClassMapper.serialize(converted.toStored(value), namingStrategy);
        }
        return ClassMapper.serialize(parseTemporalValues(property, value), namingStrategy);
    }

    /**
     * Converts one value of a map property (a key update such as {@code regional.de = x}); the
     * property's converter applies to the single value, other properties are only serialized.
     */
    public Object toStoredMapValue(final String property, final Object value,
                                   final PropertyNamingStrategy namingStrategy) {
        final ConvertedField converted = converters.get(property);
        return ClassMapper.serialize(converted == null ? value : converted.toStoredElement(value), namingStrategy);
    }

    /**
     * Converts a value used to filter on a property: the property's {@code @Convert} converter when
     * it has one (applied to the whole value, so a list field gets each element converted),
     * otherwise the built-in conversion of {@code BigDecimal} and {@code Instant}; any other value
     * is returned unchanged.
     */
    public Object toFilterValue(final String property, final Object value) {
        final ConvertedField converted = converters.get(property);
        return converted != null ? converted.toStored(value) : ConverterRegistry.toStoredBuiltIn(value);
    }

    /**
     * Converts one value matched against the elements of an array property
     * ({@code whereArrayContains}): the converter applies to the single element.
     */
    public Object toFilterElement(final String property, final Object value) {
        final ConvertedField converted = converters.get(property);
        return converted != null ? converted.toStoredElement(value) : ConverterRegistry.toStoredBuiltIn(value);
    }

    /** The converter declared with {@code @Convert} on the property, if any. */
    public Optional<Converter<Object, Object>> converterFor(final String property) {
        return Optional.ofNullable(converters.get(property)).map(ConvertedField::converter);
    }

    public Object parseTemporalValues(final String property, Object propertyValue) {
        if (propertyValue != null && temporals.containsKey(property)) {
            final Temporal temporal = temporals.get(property);
            if (temporal.value() == TemporalType.DATE) {
                propertyValue = DateUtil.getDateWithoutTime((Date) propertyValue);
            } else if (temporal.value() == TemporalType.LOCAL_DATE) {
                propertyValue = Date.from(((LocalDate) propertyValue).atStartOfDay()
                    .atZone(ZoneOffset.UTC).toInstant());
            } else if (temporal.value() == TemporalType.LOCAL_DATE_TIME) {
                propertyValue = Date.from(((LocalDateTime) propertyValue)
                    .atZone(ZoneOffset.UTC).toInstant());
            }
        }
        return propertyValue;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public void setValue(final T object, final String propertyName, Object value) {
        requireMutable(clazz);

        if (setters.containsKey(propertyName) && !propertyName.equals(createTime) && !propertyName.equals(updateTime)) {
            Method setter = setters.get(propertyName);
            Type[] params = setter.getGenericParameterTypes();
            if (params.length != 1) {
                throw new EntityDeclarationException("Setter does not have exactly one parameter");
            }

            final Class paramClass = (Class) params[0];
            Object parsedValue = paramClass.isEnum() ? Enum.valueOf(paramClass, value.toString()) : value;
            parsedValue = parseTemporalValues(propertyName, parsedValue);

            try {
                setter.invoke(object, parsedValue);
            } catch (IllegalAccessException | InvocationTargetException e) {
                throw new RuntimeException(e);
            }
        } else if (fields.containsKey(propertyName)) {
            Field field = fields.get(propertyName);

            try {
                field.set(object, value);
            } catch (IllegalAccessException e) {
                throw new RuntimeException(e);
            }
        } else {
            String message =
                    "No setter/field for " + propertyName + " found on class " + clazz.getName();
            if (properties.containsKey(propertyName.toLowerCase(Locale.US))) {
                message += " (fields/setters are case sensitive!)";
            }

            throw new EntityDeclarationException(message);
        }
    }

    public Object getValue(final T object, final String propertyName) {
        if (getters.containsKey(propertyName)) {
            Method getter = getters.get(propertyName);
            Type[] params = getter.getGenericParameterTypes();
            if (params.length != 0) {
                throw new EntityDeclarationException("found parameters for getter");
            }
            try {
                return getter.invoke(object);
            } catch (IllegalAccessException | InvocationTargetException e) {
                throw new RuntimeException(e);
            }
        } else if (fields.containsKey(propertyName)) {
            Field field = fields.get(propertyName);

            try {
                return field.get(object);
            } catch (IllegalAccessException e) {
                throw new RuntimeException(e);
            }
        } else {
            String message =
                    "No setter/field for " + propertyName + " found on class " + clazz.getName();
            if (properties.containsKey(propertyName.toLowerCase(Locale.US))) {
                message += " (fields/setters are case sensitive!)";
            }

            throw new EntityDeclarationException(message);
        }
    }

    private static boolean shouldIncludeSetter(Method method) {
        if (!method.getName().startsWith("set")) {
            return false;
        }
        // Exclude methods from Object.class
        if (method.getDeclaringClass().equals(Object.class)) {
            return false;
        }
        // Static methods
        if (Modifier.isStatic(method.getModifiers())) {
            return false;
        }
        // Has a return type
        if (!method.getReturnType().equals(Void.TYPE)) {
            return false;
        }
        // Methods without exactly one parameters
        if (method.getParameterTypes().length != 1) {
            return false;
        }
        // Excluded methods
        if (method.isAnnotationPresent(Exclude.class)) {
            return false;
        }
        return true;
    }

    private static boolean shouldIncludeField(Field field) {
        // Exclude methods from Object.class
        if (field.getDeclaringClass().equals(Object.class)) {
            return false;
        }
        // Non-public fields
        if (!Modifier.isPublic(field.getModifiers())) {
            return false;
        }
        // Static fields
        if (Modifier.isStatic(field.getModifiers())) {
            return false;
        }
        // Transient fields
        if (Modifier.isTransient(field.getModifiers())) {
            return false;
        }

        return true;
    }

    private static boolean shouldIncludeGetter(final Method method) {
        if (!method.getName().startsWith("get") && !method.getName().startsWith("is")) {
            return false;
        }
        // Exclude methods from Object.class
        if (method.getDeclaringClass().equals(Object.class)) {
            return false;
        }
        // Non-public methods
        if (!Modifier.isPublic(method.getModifiers())) {
            return false;
        }
        // Static methods
        if (Modifier.isStatic(method.getModifiers())) {
            return false;
        }
        // No return type
        if (method.getReturnType().equals(Void.TYPE)) {
            return false;
        }
        // Non-zero parameters
        if (method.getParameterTypes().length != 0) {
            return false;
        }
        // Excluded methods
        if (method.isAnnotationPresent(Exclude.class)) {
            return false;
        }
        return true;
    }

    public static String propertyName(Field field) {
        return field.getName();
    }

    private static String propertyName(Method method) {
        // future release - handle propertyName
        return serializedName(method.getName());
    }

    private static String serializedName(String methodName) {
        String[] prefixes = new String[]{"get", "set", "is"};
        String methodPrefix = null;
        for (String prefix : prefixes) {
            if (methodName.startsWith(prefix)) {
                methodPrefix = prefix;
            }
        }
        if (methodPrefix == null) {
            throw new IllegalArgumentException("Unknown Bean prefix for method: " + methodName);
        }
        String strippedName = methodName.substring(methodPrefix.length());
        // Make sure the first word or upper-case prefix is converted to lower-case
        char[] chars = strippedName.toCharArray();
        int pos = 0;
        while (pos < chars.length && Character.isUpperCase(chars[pos])) {
            chars[pos] = Character.toLowerCase(chars[pos]);
            pos++;
        }
        return new String(chars);
    }

}
