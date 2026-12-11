package io.github.bgizdov.firestore.mapper.exception;

/**
 * Thrown when a versioned write finds that the document was changed (or deleted) since the
 * version the caller read.
 */
public class OptimisticLockException extends PersistenceException {

    public OptimisticLockException(final String message, final Throwable cause) {
        super(message, cause);
    }
}
