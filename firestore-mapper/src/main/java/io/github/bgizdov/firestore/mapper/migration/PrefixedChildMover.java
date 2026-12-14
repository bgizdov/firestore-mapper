package io.github.bgizdov.firestore.mapper.migration;

import com.google.cloud.Timestamp;
import com.google.cloud.firestore.DocumentReference;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.FieldMask;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.Query;
import com.google.cloud.firestore.QueryDocumentSnapshot;
import com.google.cloud.firestore.WriteBatch;
import io.github.bgizdov.firestore.mapper.entity.EntityParentCache;
import io.github.bgizdov.firestore.mapper.entity.EntityParentCache.FieldCollectionMapping;
import io.github.bgizdov.firestore.mapper.entity.IdReference;
import io.github.bgizdov.firestore.mapper.exception.PersistenceException;
import io.github.bgizdov.firestore.mapper.provider.firestore.EntityHelper;
import io.github.bgizdov.firestore.mapper.provider.firestore.PersistenceConfig;
import io.github.bgizdov.firestore.mapper.util.BeanMapper;
import io.github.bgizdov.firestore.mapper.util.ClassMapper;
import io.github.bgizdov.firestore.mapper.util.DateHelper;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ExecutionException;

/**
 * Moves the documents of prefixed children from the 2.x layout to the 3.0 layout.
 * <p>
 * With a collection prefix, 2.x wrote a child of {@code @Parent(Person.class)} to
 * {@code person/p1/fu_employee/e1}: the segments named by a class were not prefixed, only the child's own collection
 * was. 3.0 prefixes every segment named by a class, {@code fu_person/p1/fu_employee/e1}. Segments named by a
 * literal collection are the same in both layouts, so a class whose parents are all literals has nothing to move.
 * <p>
 * For each class the mover queries the collection group of the class's prefixed collection, keeps the documents
 * whose path is the 2.x layout of that class, copies each raw (no mapper, so every stored field and value is kept) to
 * its 3.0 path and deletes the old document, in batches of at most {@value #BATCH_SIZE} documents. When the class has
 * a {@code @CreateTime} that the stored document leaves null or absent, the copy gets the old document's Firestore
 * create time, so the information is not lost by the move.
 * <p>
 * A document whose 3.0 path already holds a document is skipped and reported: the 3.0 document wins and the old one
 * stays. A run is idempotent, so it can be repeated, and a dry run reports what a run would do without writing.
 * Stop the 2.x writers before a run and start the 3.0 ones after it. Every read, write and delete is billed.
 *
 * <pre>{@code
 * MoveReport report = PrefixedChildMover.builder(firestore, config)
 *     .entityClasses(Employee.class, Timesheet.class)
 *     .dryRun(true)
 *     .run();
 * }</pre>
 */
public final class PrefixedChildMover {

    /** The most documents one batch copies and deletes; a batch holds two writes per document. */
    static final int BATCH_SIZE = 250;

    private final Firestore firestore;
    private final PersistenceConfig config;
    private final List<Class<?>> entityClasses;
    private final boolean dryRun;

    private PrefixedChildMover(final Builder builder) {
        this.firestore = builder.firestore;
        this.config = builder.config;
        this.entityClasses = List.copyOf(new LinkedHashSet<>(builder.entityClasses));
        this.dryRun = builder.dryRun;
    }

    /**
     * A mover for the documents of {@code firestore}, with the collection prefix and naming strategy of
     * {@code config}: the settings of the 3.0 service that will read the moved documents.
     */
    public static Builder builder(final Firestore firestore, final PersistenceConfig config) {
        return new Builder(Objects.requireNonNull(firestore, "firestore"), Objects.requireNonNull(config, "config"));
    }

    /** Collects the settings of a mover. */
    public static final class Builder {

        private final Firestore firestore;
        private final PersistenceConfig config;
        private final List<Class<?>> entityClasses = new ArrayList<>();
        private boolean dryRun;

        private Builder(final Firestore firestore, final PersistenceConfig config) {
            this.firestore = firestore;
            this.config = config;
        }

        /** The entity classes to move; each is an {@code @Entity} class or record. Can be called more than once. */
        public Builder entityClasses(final Class<?>... classes) {
            entityClasses.addAll(Arrays.asList(Objects.requireNonNull(classes, "classes")));
            return this;
        }

        /** Whether to only report the moves in {@link MoveReport#planned()} without writing; default false. */
        public Builder dryRun(final boolean dryRun) {
            this.dryRun = dryRun;
            return this;
        }

        /**
         * Moves the documents, or plans the moves for a dry run.
         *
         * @throws IllegalStateException                                         if no class was given
         * @throws io.github.bgizdov.firestore.mapper.entity.EntityDeclarationException if a class is not an entity
         * @throws PersistenceException                                          if Firestore fails
         */
        public MoveReport run() {
            if (entityClasses.isEmpty()) {
                throw new IllegalStateException("No entity classes to move: call entityClasses(...)");
            }
            return new PrefixedChildMover(this).run();
        }
    }

    private MoveReport run() {
        final Counts counts = new Counts();
        for (final Class<?> type : entityClasses) {
            final Layout layout = layoutOf(type);
            if (layout.needsMove()) {
                move(layout, counts);
            }
        }
        return new MoveReport(counts.moved, counts.skippedExisting, counts.planned);
    }

    private Layout layoutOf(final Class<?> type) {
        final BeanMapper<?> beanMapper = ClassMapper.getBeanMapper(type);
        final String prefix = config.getCollectionPrefix();
        final List<String> oldAncestors = new ArrayList<>();
        final List<String> newAncestors = new ArrayList<>();
        for (final FieldCollectionMapping mapping : EntityParentCache.INSTANCE.getFieldCollectionMappings(type)) {
            if (mapping.getMappedClass() == IdReference.DEFAULT.class) {
                oldAncestors.add(mapping.getCollection());
                newAncestors.add(mapping.getCollection());
            } else {
                final String name = EntityHelper.getEntity(mapping.getMappedClass()).value();
                oldAncestors.add(name);
                newAncestors.add(prefix + name);
            }
        }
        return new Layout(beanMapper, prefix + EntityHelper.getEntity(type).value(), oldAncestors, newAncestors);
    }

    private void move(final Layout layout, final Counts counts) {
        Query query = firestore.collectionGroup(layout.collection).limit(BATCH_SIZE);
        while (true) {
            final List<QueryDocumentSnapshot> page = get(query);
            final List<DocumentSnapshot> candidates = new ArrayList<>();
            for (final QueryDocumentSnapshot snapshot : page) {
                if (layout.isOldLayout(snapshot.getReference().getPath())) {
                    candidates.add(snapshot);
                }
            }
            if (!candidates.isEmpty()) {
                movePage(layout, candidates, counts);
            }
            if (page.size() < BATCH_SIZE) {
                return;
            }
            query = firestore.collectionGroup(layout.collection).limit(BATCH_SIZE)
                .startAfter(page.get(page.size() - 1));
        }
    }

    private void movePage(final Layout layout, final List<DocumentSnapshot> candidates, final Counts counts) {
        final DocumentReference[] targets = new DocumentReference[candidates.size()];
        for (int i = 0; i < targets.length; i++) {
            targets[i] = firestore.document(layout.newPath(candidates.get(i).getReference().getPath()));
        }
        final List<DocumentSnapshot> existing = get(firestore.getAll(targets, FieldMask.of(new String[0])));

        final WriteBatch batch = dryRun ? null : firestore.batch();
        long toMove = 0;
        for (int i = 0; i < targets.length; i++) {
            final DocumentSnapshot source = candidates.get(i);
            final MoveReport.Move move = new MoveReport.Move(source.getReference().getPath(), targets[i].getPath());
            if (existing.get(i).exists()) {
                counts.skippedExisting.add(move);
            } else if (dryRun) {
                counts.planned.add(move);
            } else {
                // create, not set: a document that appeared since the check fails the batch instead of being replaced
                batch.create(targets[i], layout.dataToCopy(source));
                batch.delete(source.getReference());
                toMove++;
            }
        }
        if (toMove > 0) {
            get(batch.commit());
            counts.moved += toMove;
        }
    }

    private static <V> V get(final com.google.api.core.ApiFuture<V> future) {
        try {
            return future.get();
        } catch (final InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new PersistenceException("Interrupted while moving documents", e);
        } catch (final ExecutionException e) {
            throw new PersistenceException("Failed to move documents: " + e.getCause(), e.getCause());
        }
    }

    private static List<QueryDocumentSnapshot> get(final Query query) {
        return get(query.get()).getDocuments();
    }

    private static final class Counts {
        private long moved;
        private final List<MoveReport.Move> skippedExisting = new ArrayList<>();
        private final List<MoveReport.Move> planned = new ArrayList<>();
    }

    /** The 2.x and the 3.0 collection segments above one class's documents, and the class's own collection. */
    private final class Layout {

        private final BeanMapper<?> beanMapper;
        private final String collection;
        private final List<String> oldAncestors;
        private final List<String> newAncestors;

        private Layout(final BeanMapper<?> beanMapper, final String collection, final List<String> oldAncestors,
                       final List<String> newAncestors) {
            this.beanMapper = beanMapper;
            this.collection = collection;
            this.oldAncestors = oldAncestors;
            this.newAncestors = newAncestors;
        }

        /** Whether the two layouts differ: with no prefix, or with only literal parents, they do not. */
        private boolean needsMove() {
            return !oldAncestors.equals(newAncestors);
        }

        /** Whether {@code path} is a document of this class stored at the 2.x layout. */
        private boolean isOldLayout(final String path) {
            final String[] segments = path.split("/");
            if (segments.length != 2 * oldAncestors.size() + 2 || !segments[segments.length - 2].equals(collection)) {
                return false;
            }
            for (int i = 0; i < oldAncestors.size(); i++) {
                if (!segments[2 * i].equals(oldAncestors.get(i))) {
                    return false;
                }
            }
            return true;
        }

        private String newPath(final String oldPath) {
            final String[] segments = oldPath.split("/");
            final StringBuilder path = new StringBuilder();
            for (int i = 0; i < newAncestors.size(); i++) {
                path.append(newAncestors.get(i)).append('/').append(segments[2 * i + 1]).append('/');
            }
            return path.append(collection).append('/').append(segments[segments.length - 1]).toString();
        }

        /**
         * The stored fields of {@code source} as they are, plus its Firestore create time in the {@code @CreateTime}
         * field when the stored value is null or absent.
         */
        private Map<String, Object> dataToCopy(final DocumentSnapshot source) {
            final Map<String, Object> data = new LinkedHashMap<>(source.getData() == null ? new HashMap<>() : source.getData());
            beanMapper.getCreateTime().ifPresent(property -> {
                final String storedName = beanMapper.storedName(property, config.getNamingStrategy());
                if (data.get(storedName) == null) {
                    data.put(storedName, storedCreateTime(property, source.getCreateTime()));
                }
            });
            return data;
        }

        /** The document's create time as a 3.0 {@code create} would have stored it in the field of that type. */
        private Object storedCreateTime(final String property, final Timestamp createTime) {
            final java.util.Date date = createTime.toDate();
            final Object value = beanMapper.getFields().get(property).getType() == LocalDateTime.class
                ? DateHelper.toLocalDateTime(date) : date;
            return beanMapper.toStoredValue(property, value, config.getNamingStrategy());
        }
    }
}
