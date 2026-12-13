package io.github.bgizdov.firestore.mapper.provider.firestore;

import io.github.bgizdov.firestore.mapper.util.BeanMapper;
import io.github.bgizdov.firestore.mapper.util.ClassMapper;
import io.github.bgizdov.firestore.mapper.util.PropertyNamingStrategy;

import java.util.Date;
import java.util.Map;

/** The maps that entity writes send to Firestore. */
final class EntityWrites {

    private EntityWrites() {
    }

    /**
     * The map {@code set} writes: the entity as stored, without a null {@code @CreateTime}. A merge or an
     * update leaves an omitted key alone, so the stored create time survives, and {@code set} never
     * invents one.
     */
    static <T> Map<String, Object> forSet(final BeanMapper<T> beanMapper, final T entity,
                                          final PropertyNamingStrategy namingStrategy) {
        final Map<String, Object> data = beanMapper.serialize(entity, namingStrategy);
        beanMapper.getCreateTime().ifPresent(property -> {
            final String storedName = beanMapper.storedName(property, namingStrategy);
            if (data.get(storedName) == null) {
                data.remove(storedName);
            }
        });
        return data;
    }

    /**
     * The map {@code create} writes: the entity as stored. When the id was generated ({@code generatedId}
     * is not null) it is stored in the {@code @Id} field, like an id the caller gave.
     */
    static <T> Map<String, Object> forCreate(final BeanMapper<T> beanMapper, final T entity,
                                             final PropertyNamingStrategy namingStrategy, final String generatedId) {
        final Map<String, Object> data = beanMapper.serialize(entity, namingStrategy);
        if (generatedId != null) {
            beanMapper.getId()
                    .filter(beanMapper::hasProperty)
                    .ifPresent(property -> data.put(beanMapper.storedName(property, namingStrategy), generatedId));
        }
        return data;
    }

    /**
     * Stamps {@code date} as the create time of an entity that carries none. Only a write that replaces
     * the whole document does this ({@code setOverwrite}): its body is new.
     */
    @SuppressWarnings("unchecked")
    static <T> void setCreateTimeIfAbsent(final EntityHelper entityHelper, final T entity, final Date date) {
        final BeanMapper<T> beanMapper = ClassMapper.getBeanMapper((Class<T>) entity.getClass());
        if (beanMapper.getCreateTime().isPresent() && beanMapper.getValue(entity, beanMapper.getCreateTime().get()) == null) {
            entityHelper.setCreateTime(entity, date);
        }
    }
}
