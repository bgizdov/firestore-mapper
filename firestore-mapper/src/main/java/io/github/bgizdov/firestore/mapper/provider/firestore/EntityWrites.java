package io.github.bgizdov.firestore.mapper.provider.firestore;

import com.google.cloud.Timestamp;
import io.github.bgizdov.firestore.mapper.entity.EntityDeclarationException;
import io.github.bgizdov.firestore.mapper.util.BeanMapper;
import io.github.bgizdov.firestore.mapper.util.DateHelper;
import io.github.bgizdov.firestore.mapper.util.PropertyNamingStrategy;

import java.time.LocalDateTime;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * The maps that entity writes send to Firestore, and the times, id and version they give the entity.
 * <p>
 * A write's times are kept as stamps: property names to values of the time fields. A class gets them in place
 * before it is written, as before records were entities. A record cannot be changed, so its stamps go only into the
 * written map, and {@code create} returns a new record carrying them.
 */
final class EntityWrites {

    private EntityWrites() {
    }

    /** The stamps of {@code create}: both times, the same instant. */
    static <T> Map<String, Object> createTimes(final BeanMapper<T> beanMapper, final Date date) {
        final Map<String, Object> times = new HashMap<>();
        beanMapper.getCreateTime().ifPresent(property -> times.put(property, timeValue(beanMapper, property, date)));
        beanMapper.getUpdateTime().ifPresent(property -> times.put(property, timeValue(beanMapper, property, date)));
        return times;
    }

    /** The stamps of {@code set} and of {@code set(entity, attribute)}: the update time. */
    static <T> Map<String, Object> updateTimes(final BeanMapper<T> beanMapper, final Date date) {
        final Map<String, Object> times = new HashMap<>();
        beanMapper.getUpdateTime().ifPresent(property -> times.put(property, timeValue(beanMapper, property, date)));
        return times;
    }

    /**
     * The stamps of {@code setOverwrite}: the update time, and the create time when the entity carries none. Only a
     * write that replaces the whole document stamps a create time: its body is new.
     */
    static <T> Map<String, Object> overwriteTimes(final BeanMapper<T> beanMapper, final T entity, final Date date) {
        final Map<String, Object> times = updateTimes(beanMapper, date);
        beanMapper.getCreateTime()
                .filter(property -> beanMapper.getValue(entity, property) == null)
                .ifPresent(property -> times.put(property, timeValue(beanMapper, property, date)));
        return times;
    }

    /** {@code date} as a value of the time field: a {@code LocalDateTime} for such a field, else the {@code Date}. */
    private static <T> Object timeValue(final BeanMapper<T> beanMapper, final String property, final Date date) {
        return beanMapper.getFields().get(property).getType() == LocalDateTime.class
                ? DateHelper.toLocalDateTime(date) : date;
    }

    /** Sets the stamps on a class in place, before it is written; a record is left as it is. */
    static <T> void stampInPlace(final BeanMapper<T> beanMapper, final T entity, final Map<String, Object> times) {
        if (!beanMapper.isRecord()) {
            beanMapper.with(entity, times);
        }
    }

    /** The entity as stored, with the stamps in their stored form. */
    static <T> Map<String, Object> serialize(final BeanMapper<T> beanMapper, final T entity,
                                             final PropertyNamingStrategy namingStrategy, final Map<String, Object> times) {
        final Map<String, Object> data = beanMapper.serialize(entity, namingStrategy);
        times.forEach((property, value) ->
                data.put(beanMapper.storedName(property, namingStrategy), beanMapper.toStoredValue(property, value, namingStrategy)));
        return data;
    }

    /**
     * The map {@code set} writes: the entity as stored with its stamps, without a null {@code @CreateTime}. A merge or an
     * update leaves an omitted key alone, so the stored create time survives, and {@code set} never invents one.
     */
    static <T> Map<String, Object> forSet(final BeanMapper<T> beanMapper, final T entity,
                                          final PropertyNamingStrategy namingStrategy, final Map<String, Object> times) {
        final Map<String, Object> data = serialize(beanMapper, entity, namingStrategy, times);
        beanMapper.getCreateTime().ifPresent(property -> {
            final String storedName = beanMapper.storedName(property, namingStrategy);
            if (data.get(storedName) == null) {
                data.remove(storedName);
            }
        });
        return data;
    }

    /**
     * The map {@code create} writes: the entity as stored with its stamps. When the id was generated
     * ({@code generatedId} is not null) it is stored in the {@code @Id} field, like an id the caller gave.
     */
    static <T> Map<String, Object> forCreate(final BeanMapper<T> beanMapper, final T entity,
                                             final PropertyNamingStrategy namingStrategy, final String generatedId,
                                             final Map<String, Object> times) {
        final Map<String, Object> data = serialize(beanMapper, entity, namingStrategy, times);
        if (generatedId != null) {
            beanMapper.getId()
                    .filter(beanMapper::hasProperty)
                    .ifPresent(property -> data.put(beanMapper.storedName(property, namingStrategy), generatedId));
        }
        return data;
    }

    /**
     * The entity {@code create} returns, given what the write stored: its stamps, the document id and, when not null,
     * the version. A class gets them in place and is returned; a record is copied and the copy is returned.
     *
     * @throws EntityDeclarationException if the entity has no {@code @Id} field
     */
    static <T> T created(final BeanMapper<T> beanMapper, final T entity, final Map<String, Object> times,
                         final String id, final Timestamp version) {
        final String idProperty = beanMapper.getId()
                .orElseThrow(() -> new EntityDeclarationException("unable to access id field: " + entity.getClass()));
        final Map<String, Object> values = new HashMap<>(times);
        values.put(idProperty, id);
        if (version != null) {
            values.put(beanMapper.getVersion().orElseThrow(), beanMapper.versionValue(version));
        }
        return beanMapper.with(entity, values);
    }
}
