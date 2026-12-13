package io.github.bgizdov.firestore.mapper.provider.firestore;

import com.google.cloud.firestore.FieldPath;
import io.github.bgizdov.firestore.mapper.exception.PersistenceException;
import io.github.bgizdov.firestore.mapper.metadata.AttributeValue;
import io.github.bgizdov.firestore.mapper.metadata.MapAttributeValue;
import io.github.bgizdov.firestore.mapper.metadata.ValuePath;
import io.github.bgizdov.firestore.mapper.util.BeanMapper;
import io.github.bgizdov.firestore.mapper.util.ClassMapper;
import io.github.bgizdov.firestore.mapper.util.PropertyNamingStrategy;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

public class AttributeValueHelper {

    private final EntityHelper entityHelper;
    private final PropertyNamingStrategy namingStrategy;

    /** A helper that writes stored names with {@code namingStrategy}, the strategy of the service it serves. */
    public AttributeValueHelper(final PropertyNamingStrategy namingStrategy) {
        entityHelper = EntityHelper.INSTANCE;
        this.namingStrategy = Objects.requireNonNull(namingStrategy, "namingStrategy");
    }

    public <T> T createEntity(final List<AttributeValue<T, ?>> attributeValues) {
        try {
            final Constructor<T> constructor = getDeclaringClass(attributeValues).getConstructor();
            constructor.setAccessible(true);
            final T entity = constructor.newInstance();
            populateValues(entity, attributeValues);
            entityHelper.validateIdsNotNull(entity);
            return entity;
        } catch (final Exception e) {
            throw new PersistenceException(e);
        }
    }

    public <T> List<FieldPath> getFieldPaths(final List<AttributeValue<T, ?>> attributeValues) {
        return attributeValues
                .stream()
                .map(this::toFieldPath)
                .collect(Collectors.toList());
    }

    private <T> void populateValues(final T entity, final List<AttributeValue<T, ?>> attributeValues) {
        attributeValues
                .forEach(attributeValue -> {
                    final Field field = attributeValue.getAttribute().getField();
                    field.setAccessible(true);
                    try {
                        if (MapAttributeValue.class.isAssignableFrom(attributeValue.getClass())) {
                            field.set(entity, getMapValueForField(entity, attributeValue, field));
                        } else {
                            field.set(entity, attributeValue.getAttributeValue().getValue());
                        }
                    } catch (final IllegalAccessException e) {
                        throw new PersistenceException(e);
                    }
                });
    }

    @SuppressWarnings("unchecked")
    private <T> Map getMapValueForField(final T entity, final AttributeValue attributeValue, final Field field) throws IllegalAccessException {
        final MapAttributeValue mapAttribute = (MapAttributeValue) attributeValue;
        Map map = (Map) field.get(entity);
        if (mapAttribute.isKeyUpdate()) {
            if (map == null) {
                map = new HashMap();
            }
            map.put(mapAttribute.getKey(), mapAttribute.getMapValue().getValue());
        } else {
            map = (Map) mapAttribute.getAttributeValue().getValue();
        }
        return map;
    }

    /**
     * The stored name of a field under this helper's strategy, the name {@code set(entity)} writes it
     * under in the same service.
     */
    public String storedName(final Class<?> declaringClass, final String javaName) {
        return ClassMapper.getBeanMapper(declaringClass).storedName(javaName, namingStrategy);
    }

    /**
     * The fields of a key-based {@code updateFields} in their stored form: each top-level name is a Java
     * property name of the class the keys belong to, translated to its stored name. A name that is a
     * stored property of the class also has its value converted the way {@code set(entity)} converts it.
     */
    public <T> Map<String, Object> storedFields(final List<AttributeValue<T, ?>> keys,
                                                final Map<String, Object> fields) {
        final BeanMapper<T> beanMapper = ClassMapper.getBeanMapper(getDeclaringClass(keys));
        final Map<String, Object> result = new HashMap<>();
        for (final Map.Entry<String, Object> entry : fields.entrySet()) {
            final String name = entry.getKey();
            final Object value = beanMapper.hasProperty(name)
                    ? beanMapper.toStoredValue(name, entry.getValue(), namingStrategy)
                    : ClassMapper.serialize(entry.getValue(), namingStrategy);
            result.put(beanMapper.storedName(name, namingStrategy), value);
        }
        return result;
    }

    private <T> FieldPath toFieldPath(final AttributeValue<T, ?> attributeValue) {
        if (attributeValue instanceof MapAttributeValue) {
            final MapAttributeValue mapAttributeValue = (MapAttributeValue) attributeValue;
            if (mapAttributeValue.isKeyUpdate()) {
                return FieldPath.of(storedName(mapAttributeValue.getAttribute().getDeclaringType(),
                        mapAttributeValue.getAttribute().getName()), mapAttributeValue.getKey().toString());
            }
        }
        return FieldPath.of(storedName(attributeValue.getAttribute().getDeclaringType(), attributeValue.getAttribute().getName()));
    }

    private <T> Class<T> getDeclaringClass(final List<AttributeValue<T, ?>> attributeValues) {
        if (attributeValues.size() == 0) {
            throw new IllegalStateException("No Keys provided");
        }

        return attributeValues.get(0).getAttribute().getDeclaringType();
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public <T> Map<String, Object> convertToObjectMap(final List<AttributeValue<T, ?>> attributeValues) {
        final Map<String, Object> result = new HashMap<>();

        if (attributeValues.isEmpty()) {
            return result;
        }

        final Class<T> declaringType = attributeValues.get(0).getAttribute().getDeclaringType();
        final BeanMapper<T> beanMapper = ClassMapper.getBeanMapper(declaringType);

        for (AttributeValue<T, ?> attributeValue : attributeValues) {
            final String propertyName = attributeValue.getAttribute().getName();
            final String storedName = beanMapper.storedName(propertyName, namingStrategy);
            if (MapAttributeValue.class.isAssignableFrom(attributeValue.getClass())
                    && ((MapAttributeValue) attributeValue).isKeyUpdate()) {
                final MapAttributeValue mapAttributeValue = (MapAttributeValue) attributeValue;
                if (!(mapAttributeValue.getKey() instanceof String)) {
                    throw new IllegalArgumentException("Object keys are not supported in firebase/firestore");
                }
                final Map<String, Object> mapField = (Map<String, Object>) result.getOrDefault(storedName, new HashMap<>());
                mapField.put((String) mapAttributeValue.getKey(), beanMapper.toStoredMapValue(propertyName,
                        mapAttributeValue.getMapValue().getValue(), namingStrategy));
                result.put(storedName, mapField);
            } else {
                // the same conversion BeanMapper.serialize applies
                result.put(storedName, beanMapper.toStoredValue(propertyName,
                        attributeValue.getAttributeValue().getValue(), namingStrategy));
            }
        }

        return result;
    }

    public void addValuePaths(final Map<String, Object> objectMap, final List<ValuePath<?>> valuePaths) {
        for (ValuePath<?> valuePath : valuePaths) {
            addValuePath(objectMap, valuePath, 0);
        }
    }

    public List<FieldPath> convertValuePathToFieldPaths(List<ValuePath<?>> valuePaths) {
        return valuePaths
                .stream()
                .map(valuePath -> FieldPath.of(valuePath.getPath()))
                .collect(Collectors.toList());
    }

    @SuppressWarnings("unchecked")
    private void addValuePath(final Map<String, Object> objectMap, final ValuePath valuePath, final int index) {
        if (index + 1 >= valuePath.getPath().length) {
            objectMap.put(valuePath.getPath()[index], ClassMapper.serialize(valuePath.getValue(), namingStrategy));
            return;
        }

        final Map<String, Object> out = (Map<String, Object>) objectMap.getOrDefault(valuePath.getPath()[index], new HashMap<>());
        addValuePath(out, valuePath, index + 1);
        objectMap.put(valuePath.getPath()[index], out);

    }
}
