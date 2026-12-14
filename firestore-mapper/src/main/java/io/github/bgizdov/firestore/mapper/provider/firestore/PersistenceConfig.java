package io.github.bgizdov.firestore.mapper.provider.firestore;

import io.github.bgizdov.firestore.mapper.util.PropertyNamingStrategies;
import io.github.bgizdov.firestore.mapper.util.PropertyNamingStrategy;

import java.util.Objects;

/**
 * The settings of one {@code PersistenceService}: the naming strategy and the collection prefix.
 * Immutable. Build one with {@link #builder()} and pass it to {@link PersistenceServiceFactory#create}.
 */
public final class PersistenceConfig {

    private final PropertyNamingStrategy namingStrategy;
    private final String collectionPrefix;

    private PersistenceConfig(final Builder builder) {
        this.namingStrategy = builder.namingStrategy;
        this.collectionPrefix = builder.collectionPrefix;
    }

    public static Builder builder() {
        return new Builder();
    }

    public PropertyNamingStrategy getNamingStrategy() {
        return namingStrategy;
    }

    public String getCollectionPrefix() {
        return collectionPrefix;
    }

    @Override
    public boolean equals(final Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof PersistenceConfig)) {
            return false;
        }
        final PersistenceConfig that = (PersistenceConfig) other;
        return namingStrategy.equals(that.namingStrategy) && collectionPrefix.equals(that.collectionPrefix);
    }

    @Override
    public int hashCode() {
        return Objects.hash(namingStrategy, collectionPrefix);
    }

    @Override
    public String toString() {
        return "PersistenceConfig{namingStrategy=" + namingStrategy + ", collectionPrefix='" + collectionPrefix + "'}";
    }

    public static final class Builder {

        private PropertyNamingStrategy namingStrategy = PropertyNamingStrategies.NONE;
        private String collectionPrefix = "";

        private Builder() {
        }

        /** The naming strategy for stored field names; default {@code PropertyNamingStrategies.NONE}, never null. */
        public Builder namingStrategy(final PropertyNamingStrategy namingStrategy) {
            this.namingStrategy = Objects.requireNonNull(namingStrategy, "namingStrategy");
            return this;
        }

        /** The prefix of every collection name; default empty, never null. */
        public Builder collectionPrefix(final String collectionPrefix) {
            this.collectionPrefix = Objects.requireNonNull(collectionPrefix, "collectionPrefix");
            return this;
        }

        public PersistenceConfig build() {
            return new PersistenceConfig(this);
        }
    }
}
