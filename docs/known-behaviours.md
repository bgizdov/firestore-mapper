# Known behaviours

These are behaviours of 2.0.0 that can surprise you. Most are pinned by a test, so they will not change unnoticed. Where a workaround exists, it is given. Each item links to the page that covers it in detail.

## Reading and paths

- **A prefixed child cannot be read through `subCollection`.** With a collection prefix, `@Parent(X.class)` entities are written to `person/p1/fu_employee/e1`, but `subCollection` reads `fu_person/p1/fu_employee` and finds nothing. `QueryBuilder.withKeys(...)` with `findById` builds the written path, and `collectionGroup` uses the prefixed name, so both find it. Still, do not use a prefix with sub-collection entities. See [naming and prefix](naming-and-prefix.md#collection-prefix).
- **`@Parent(X.class)` plus `@IdReference(X.class)` on one field fails.** Building the path throws an `IllegalStateException` ("Duplicate key"). Use `@Parent(X.class)` alone on that field. See [sub-collections](sub-collections.md#declarations-that-do-not-work).
- **`select(Attribute)` ignores the naming strategy.** It sends the Java field name. Pass the stored name to `select(String...)` instead. See [querying](querying.md#selecting-fields).
- **`List<? extends Number>` fields cannot be read.** Declare the element type, such as `List<Long>`. See [types](types-and-polymorphism.md#supported-field-types).
- **`Long.MAX_VALUE` passes the long-to-double check.** Read into a `double` field, it is accepted and becomes `9.223372036854775807E18`. See [types](types-and-polymorphism.md#supported-field-types).

## Writing

- **`set(entity)` writes nulls and re-stamps the create time.** A `null` field overwrites the stored value, and an entity without a create time gets a new one on every call. To change a few fields without this, use `set(SetAttribute)`. See [writing](writing.md#sett).
- **`setOverwrite` re-stamps the create time** in the same way, and replaces the whole document. See [writing](writing.md#setoverwrite).
- **Batch and transaction `set(entity)` replace the document.** Unlike `PersistenceService.set`, which merges, they write with no merge, like `setOverwrite`. Keys the class does not map are removed from the stored document. See [transactions and batches](transactions-and-batches.md#setentity-replaces-the-document).
- **A missing parent id throws a `NullPointerException`.** `create`, `delete`, `set` and `QueryBuilder.withKeys` on a sub-collection entity without its parent id fail this way before anything is sent; the attribute-based writes wrap it in a `PersistenceException`. `withKeys` without the `@Id` or an `@IdReference` value throws a `PersistenceException` instead, whose cause names the field ("Id/IdReferences are required: personId"). See [writing](writing.md).
- **Batch and transaction `set(entity)` write the create time as `null`** unless the entity already carries one. Load the entity first and pass that one in. See [transactions and batches](transactions-and-batches.md#create-and-update-times).
- **`create` with a generated id stores the id field as `null`.** The id is only in the document path and on the returned entity. See [writing](writing.md#create).
- **`update(UpdateAttribute)` with a map entry or a `ValuePath` replaces the whole top-level field.** To change one key and keep the rest, use `set(SetAttribute)`. See [writing](writing.md#updateupdateattribute).
- **`updateFields(path, ...)` takes a literal document path.** The collection prefix is not applied, so include it yourself. See [writing](writing.md#updatefields).
- **Attribute-based writes ignore the naming strategy.** `set(SetAttribute)`, `update(UpdateAttribute)` and `remove(RemoveAttribute)` use the Java field name, in the service, in batches and in transactions, and so does the service-only `set(entity, attribute)`. Only fields whose name the strategy changes are affected. Under `SNAKE_CASE`, `set(person, Person_.lastModified)` fails; `set(SetAttribute)` and `update(UpdateAttribute)` add a stray `displayName` key next to `display_name`, including for the update time, which gets a second key next to `last_modified`; `remove` deletes nothing. Use `updateFields(path, Map)`, which translates the top-level keys, or `set(entity)`. See [naming and prefix](naming-and-prefix.md#places-that-do-not-use-the-strategy) and [writing](writing.md#setsetattribute).

## Setup and declarations

- **The naming strategy and the prefix are JVM-wide.** Every `PersistenceServiceFactory.create` call that passes them changes them for all services. Set them once at start-up. See [naming and prefix](naming-and-prefix.md#one-setting-for-the-whole-jvm).
- **JaCoCo breaks metadata classes unless you exclude them.** JaCoCo adds a synthetic `$jacocoData` field to every instrumented class. The library rejects it in a metadata class with an `EntityDeclarationException`. The message is "field should be of type Attribute: $jacocoData" when the entity class is instrumented too, which is the usual case, and "field not mapped correctly: $jacocoData" when only the metadata class is. Exclude your metadata classes from instrumentation, for example `<exclude>com/example/app/entity/*_</exclude>` in the `jacoco-maven-plugin` configuration, with your own package. This repository does the same for its test metadata classes. See [entities](entities.md#metadata-classes).
- **`@Entity` is not inherited.** A subclass needs its own `@Entity`, or saving it throws an `EntityDeclarationException`. See [entities](entities.md#entity-and-the-collection-name).
- **No Jackson type information is written.** `@JsonSubTypes` is only read. Set the discriminator field yourself before you save. See [types and polymorphism](types-and-polymorphism.md#subclasses-chosen-by-a-field-jsonsubtypes).

## Tests

- **The library is tested against the Firestore emulator only.** No test runs against a real Firestore project. The emulator does not check indexes, so a query that needs an index works in tests and can fail on a real project. See [getting started](getting-started.md#run-against-the-emulator) and [querying](querying.md#indexes).
