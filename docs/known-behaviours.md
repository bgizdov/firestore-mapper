# Known behaviours

These are behaviours of 2.3.0 that can surprise you. Most are pinned by a test, so they will not change unnoticed. Where a workaround exists, it is given. Each item links to the page that covers it in detail.

## Upgrading from 2.x

- **A prefixed child is stored under its prefixed parent.** With a collection prefix, a child declared with `@Parent(X.class)` is now written to and read from `fu_person/p1/fu_employee/e1`, at any depth. In 2.x the parent segment (and every class-named ancestor) was left unprefixed: `person/p1/fu_employee/e1`. A child that names its parent by a literal collection, such as `@Parent(collection = "fu_person")`, stays where it was, so apps that used that as a workaround see no change. Without a prefix nothing changes. Documents written by 2.x under the old path are not found by 3.0: `findById` and `subCollection` return nothing, `set` and `create` write a second copy at the new path, and `delete` removes nothing. `collectionGroup` still sees both, because the collection id is the same. Move the data before you run 3.0 writers. See [naming and prefix](naming-and-prefix.md#collection-prefix) and [sub-collections](sub-collections.md).
- **Paths you built by hand for prefixed children change too.** `updateFields(path, ...)` and `update(path, field, value)` still take a literal path, so `person/p1/fu_employee/e1` must become `fu_person/p1/fu_employee/e1`. The old path fails with a `PersistenceException` (not found), not silently. The new key-based overloads build the path for you.
- **New abstract methods.** `PersistenceService` gained `updateFields(List<AttributeValue<T, ?>> keys, String field, Object value)` and `updateFields(keys, Map)`. `WriteBatch`, and so `Transaction`, gained `update(keys, field, value)`. A class of your own that implements these interfaces no longer compiles until it adds them. See [writing](writing.md#updatefields).
- **`QueryBuilder.getPath()` and `EntityHelper.getDocumentPath` return the new path** for a prefixed child. Page tokens issued by 2.x for a prefixed child hold the old paths and may not resume under 3.0; start the listing again.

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

- **The naming strategy and the prefix are JVM-wide.** Every `PersistenceServiceFactory.create` call that passes them changes them for all services. Set them once at start-up. See [naming and prefix](naming-and-prefix.md#one-setting-for-the-whole-jvm).
- **Generated metadata classes cover declared fields only.** A field a class inherits gets no attribute in that class's generated metadata class, the same rule as for hand-written classes. See [entities](entities.md#generated-by-the-processor).
- **A hand-written metadata class wins over the generated one.** If a class with the generated name exists, in your sources or on the class path, the processor keeps it and warns. A hand-written class is filled only by the package scan, so with `PersistenceServiceFactory.create(firestore)` and no packages its attributes stay `null` and queries that use them fail. When you mix both kinds, pass the packages of the hand-written classes; the scan then also sets the generated classes' attributes again, to equal values. See [entities](entities.md#written-by-hand).
- **JaCoCo breaks metadata classes unless you exclude them.** JaCoCo adds a synthetic `$jacocoData` field to every instrumented class. The library rejects it in a metadata class with an `EntityDeclarationException`. The message is "field should be of type Attribute: $jacocoData" when the entity class is instrumented too, which is the usual case, and "field not mapped correctly: $jacocoData" when only the metadata class is. Exclude your metadata classes from instrumentation, for example `<exclude>com/example/app/entity/*_</exclude>` in the `jacoco-maven-plugin` configuration, with your own package. This repository does the same for its test metadata classes. A generated class is affected only when it is in a package the factory scans. See [entities](entities.md#written-by-hand).
- **`@Entity` is not inherited.** A subclass needs its own `@Entity`, or saving it throws an `EntityDeclarationException`. See [entities](entities.md#entity-and-the-collection-name).
- **No Jackson type information is written.** `@JsonSubTypes` is only read. Set the discriminator field yourself before you save. See [types and polymorphism](types-and-polymorphism.md#subclasses-chosen-by-a-field-jsonsubtypes).

## Tests

- **The library is tested against the Firestore emulator only.** No test runs against a real Firestore project. The emulator does not check indexes, so a query that needs an index works in tests and can fail on a real project. See [getting started](getting-started.md#run-against-the-emulator) and [querying](querying.md#indexes).
