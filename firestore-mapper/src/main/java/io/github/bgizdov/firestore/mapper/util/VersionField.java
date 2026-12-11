package io.github.bgizdov.firestore.mapper.util;

import io.github.bgizdov.firestore.mapper.entity.Version;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/** Finds the {@link Version} field of a class without building a full bean mapper. */
final class VersionField {

    private static final ConcurrentMap<Class<?>, Optional<String>> NAMES = new ConcurrentHashMap<>();

    private VersionField() {
    }

    /** The name of the first {@code @Version} field in the class hierarchy, if any (not validated). */
    static Optional<String> nameOf(final Class<?> type) {
        return NAMES.computeIfAbsent(type, t -> {
            for (Class<?> c = t; c != null && c != Object.class; c = c.getSuperclass()) {
                for (Field field : c.getDeclaredFields()) {
                    if (!Modifier.isStatic(field.getModifiers()) && field.isAnnotationPresent(Version.class)) {
                        return Optional.of(field.getName());
                    }
                }
            }
            return Optional.empty();
        });
    }
}
