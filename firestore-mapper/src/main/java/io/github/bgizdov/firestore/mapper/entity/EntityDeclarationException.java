package io.github.bgizdov.firestore.mapper.entity;

public class EntityDeclarationException extends RuntimeException {
    public EntityDeclarationException(final String message) {
        super(message);
    }

    public EntityDeclarationException(final Throwable cause) {
        super(cause);
    }
}
