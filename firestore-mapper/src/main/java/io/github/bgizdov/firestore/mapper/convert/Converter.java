package io.github.bgizdov.firestore.mapper.convert;

/**
 * Converts between a Java type {@code J} and the form {@code S} that is stored in Firestore.
 *
 * <p>The stored type {@code S} must be one of the native Firestore types: {@code String},
 * {@code Long}, {@code Double}, {@code Boolean}, {@code com.google.cloud.Timestamp},
 * {@code com.google.cloud.firestore.Blob}, {@code com.google.cloud.firestore.GeoPoint},
 * {@code com.google.cloud.firestore.DocumentReference}, {@code Map} or {@code List}.
 *
 * <p>Implementations need a public no-argument constructor and must declare {@code J} and
 * {@code S} as concrete type arguments (on the class or one of its superclasses). Neither method
 * is ever called with {@code null}: null values are stored and read as null without conversion.
 *
 * @param <J> the Java type
 * @param <S> the stored type
 */
public interface Converter<J, S> {

    /** Converts a non-null Java value to its stored form. */
    S toStored(J value);

    /** Converts a non-null stored value back to the Java type. */
    J fromStored(S stored);
}
