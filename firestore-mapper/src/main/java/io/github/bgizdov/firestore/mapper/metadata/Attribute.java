package io.github.bgizdov.firestore.mapper.metadata;

import java.lang.reflect.Field;

public interface Attribute<T, V> {

    Field getField();

    Class<T> getDeclaringType();

    String getName();
}
