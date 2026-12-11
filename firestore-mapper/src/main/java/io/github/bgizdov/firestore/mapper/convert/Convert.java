package io.github.bgizdov.firestore.mapper.convert;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Stores a field through the given {@link Converter}. The converter's stored type must be one of
 * the native Firestore types listed on {@link Converter}. Null values are never passed to the
 * converter.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface Convert {

    /** The converter class, instantiated once through its public no-argument constructor. */
    Class<? extends Converter<?, ?>> value();
}
