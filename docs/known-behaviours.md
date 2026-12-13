# Known behaviours

These are behaviours of 2.3.0 that can surprise you. Most are pinned by a test, so they will not change unnoticed. Where a workaround exists, it is given. Each item links to the page that covers it in detail.

## Upgrading from 2.x

- **A prefixed child is stored under its prefixed parent.** With a collection prefix, a child declared with `@Parent(X.class)` is now written to and read from `fu_person/p1/fu_employee/e1`, at any depth. In 2.x the parent segment (and every class-named ancestor) was left unprefixed: `person/p1/fu_employee/e1`. A child that names its parent by a literal collection, such as `@Parent(collection = "fu_person")`, stays where it was, so apps that used that as a workaround see no change. Without a prefix nothing changes. Documents written by 2.x under the old path are not found by 3.0: `findById` and `subCollection` return nothing, `set` and `create` write a second copy at the new path, and `delete` removes nothing. `collectionGroup` still sees both, because the collection id is the same. Move the data before you run 3.0 writers. See [naming and prefix](naming-and-prefix.md#collection-prefix) and [sub-collections](sub-collections.md).
- **Paths you built by hand for prefixed children change too.** `updateFields(path, ...)` and `update(path, field, value)` still take a literal path, so `person/p1/fu_employee/e1` must become `fu_person/p1/fu_employee/e1`. The old path fails with a `PersistenceException` (not found), not silently. The new key-based overloads build the path for you.
- **New abstract methods.** `PersistenceService` gained `updateFields(List<AttributeValue<T, ?>> keys, String field, Object value)` and `updateFields(keys, Map)`. `WriteBatch`, and so `Transaction`, gained `update(keys, field, value)`. A class of your own that implements these interfaces no longer compiles until it adds them. See [writing](writing.md#updatefields).
- **`QueryBuilder.resolvePath(config)` and `EntityHelper.getDocumentPath` return the new path** for a prefixed child. Page tokens issued by 2.x for a prefixed child hold the old paths and may not resume under 3.0; start the listing again.
- **Settings belong to each service.** In 2.x the naming strategy and the prefix were kept in one shared object, so each `PersistenceServiceFactory.create` call changed them for every service in the JVM, and a class kept the strategy it was first mapped with. Now each service keeps its own and creating a service changes no other. `EntityHelper.INSTANCE`, `getPropertyNamingStrategy`, `setPropertyNamingStrategy` and `setCollectionNamePrefix` are removed; build an `EntityHelperImpl` from a `PersistenceConfig` if you need one. A query holds no settings: `QueryBuilder.getPath()` is replaced by `resolvePath(PersistenceConfig)`, and the service that runs a query applies its own prefix and strategy. See [naming and prefix](naming-and-prefix.md#settings-belong-to-the-service).
- **`withKeys` checks its keys when it is called.** It no longer builds an entity, so it needs no public no-argument constructor. A missing `@Id`, `@IdReference` or parent id value fails at the `withKeys` call with the same exceptions as before. An entity with no `@Id` field now throws an `EntityDeclarationException` there; 2.x returned a query on the whole collection.

- **No classpath scan: hand-written metadata classes fill themselves.** `PersistenceServiceFactory.create` takes no packages any more, and `PersistenceServiceFactory.create(firestore, String...)` and its two siblings are gone, so a call that passes packages does not compile. `PersistenceService.init()`, `MetadataProcessor`, `@EnableMetadata`, `MetadataScanner` and `ClassLoaderUtil` are removed, and so is the `reflections` dependency. A hand-written metadata class that only declares `public static volatile` fields compiles, but its attributes stay `null` and the first use throws a `NullPointerException` saying the metadata class is not filled. Give every field an initializer: `public static final Attribute<Audit, String> id = Attributes.attribute(Audit.class, "id");`. Or delete the class and let the processor generate it. The processor reports a non-final static `Attribute` field in a hand-written class as a warning, and a field that is not a field of the entity as an error. See [entities](entities.md#written-by-hand).
- **Settings go in a `PersistenceConfig`.** `create(firestore, namingStrategy)` and `create(firestore, prefix, namingStrategy)` are replaced by `create(firestore, PersistenceConfig)`. See [naming and prefix](naming-and-prefix.md).

## Upgrading from 2.1.1

- **`Instant` changes shape.** Before 2.2.0 an `Instant` field was written as a map `{epochSecond, nano}`. 2.2.0 writes a Firestore `Timestamp` and reads that. Documents written earlier keep the old shape, so migrate them before reading them into an `Instant` field. See [types and polymorphism](types-and-polymorphism.md#instant).
- **Records nested in entities are stored as their components.** 2.1.1 stored a record field, list element or map value as an empty map `{}`. 2.2.0 writes its components and reads them back. Documents written by 2.1.1 hold `{}`, which has no components to read. See [types and polymorphism](types-and-polymorphism.md#records).
- **`BigDecimal` values in `Attribute` filters are sent as doubles.** 2.1.1 passed the `BigDecimal` through, so the filter never matched the stored doubles. 2.2.0 converts it with the same exact-double rule as writes, so it now matches. A value that is not an exact double throws an `EntityDeclarationException` at the `where` call. See [querying](querying.md#conditions).
- **New abstract methods.** `PersistenceService` gained `find(Projection)`, the four `page` methods, `sum`, `average` and `aggregate`. `Query` gained `project`. A class of your own that implements either interface no longer compiles until it adds them.

## Writing

- **`set(entity)` writes nulls and re-stamps the create time.** A `null` field overwrites the stored value, and an entity without a create time gets a new one on every call. To change a few fields without this, use `set(SetAttribute)`. See [writing](writing.md#sett).
- **`setOverwrite` re-stamps the create time** in the same way, and replaces the whole document. See [writing](writing.md#setoverwrite).
- **Batch and transaction `set(entity)` replace the document.** Unlike `PersistenceService.set`, which merges, they write with no merge, like `setOverwrite`. Keys the class does not map are removed from the stored document. See [transactions and batches](transactions-and-batches.md#setentity-replaces-the-document).
- **A missing parent id throws a `NullPointerException`.** `create`, `delete`, `set` and `QueryBuilder.withKeys` on a sub-collection entity without its parent id fail this way before anything is sent, with the message "parent id cannot be null: <field>" naming the parent field; the attribute-based writes wrap it in a `PersistenceException`. `withKeys` without the `@Id` or an `@IdReference` value throws a `PersistenceException` instead, whose cause names the field ("Id/IdReferences are required: personId"). See [writing](writing.md).
- **Batch and transaction `set(entity)` write the create time as `null`** unless the entity already carries one. Load the entity first and pass that one in. See [transactions and batches](transactions-and-batches.md#create-and-update-times).
- **`create` with a generated id stores the id field as `null`.** The id is only in the document path and on the returned entity. See [writing](writing.md#create).
- **`update(UpdateAttribute)` with a map entry or a `ValuePath` replaces the whole top-level field.** To change one key and keep the rest, use `set(SetAttribute)`. See [writing](writing.md#updateupdateattribute).
- **`updateFields(path, ...)` takes a literal document path.** The collection prefix is not applied, so include it yourself, or use the key-based `updateFields(keys, ...)`, which applies it. See [writing](writing.md#updatefields).

## Types

- **`Instant` keeps microseconds.** Firestore stores microseconds, so finer precision is dropped on write.
- **Records are values, not entities, until 3.0.** A record can be a nested value or a projection result, but `@Entity` on a record is rejected. See [types and polymorphism](types-and-polymorphism.md#records).

## Setup and declarations

- **Generated metadata classes cover declared fields only.** A field a class inherits gets no attribute in that class's generated metadata class, the same rule as for hand-written classes. See [entities](entities.md#generated-by-the-processor).
- **A hand-written metadata class wins over the generated one.** If a class with the generated name exists, in your sources or on the class path, the processor keeps it and warns. Both kinds fill their own attributes, so nothing needs to be registered. See [entities](entities.md#written-by-hand).
- **`@Entity` is not inherited.** A subclass needs its own `@Entity`, or saving it throws an `EntityDeclarationException`. See [entities](entities.md#entity-and-the-collection-name).
- **No Jackson type information is written.** `@JsonSubTypes` is only read. Set the discriminator field yourself before you save. See [types and polymorphism](types-and-polymorphism.md#subclasses-chosen-by-a-field-jsonsubtypes).

## Tests

- **The library is tested against the Firestore emulator only.** No test runs against a real Firestore project. The emulator does not check indexes, so a query that needs an index works in tests and can fail on a real project. See [getting started](getting-started.md#run-against-the-emulator) and [querying](querying.md#indexes).
