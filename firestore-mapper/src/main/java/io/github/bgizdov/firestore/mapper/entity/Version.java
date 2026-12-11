package io.github.bgizdov.firestore.mapper.entity;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks the field that holds the document's version for optimistic locking. The version is the
 * document's update time as the server reports it: it is set on every read and after every
 * versioned write, and it is never stored as a field. The field type is {@link java.time.Instant}
 * or {@link com.google.cloud.Timestamp}.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface Version {
}
