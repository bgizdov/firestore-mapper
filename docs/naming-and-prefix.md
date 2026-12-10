# Naming strategy and collection prefix

By default a field is stored under its Java name. A property naming strategy changes the stored name. A collection name prefix puts a fixed string in front of every collection name. Both are set when you create the service.

## Naming strategies

`PropertyNamingStrategies` has seven strategies. The table shows the stored name of the `lastModified` field of `Person`.

| Strategy | Stored name |
| --- | --- |
| `NONE` (the default) | `lastModified` |
| `LOWER_CAMEL_CASE` | `lastModified` |
| `UPPER_CAMEL_CASE` | `LastModified` |
| `SNAKE_CASE` | `last_modified` |
| `KEBAB_CASE` | `last-modified` |
| `LOWER_DOT_CASE` | `last.modified` |
| `LOWER_CASE` | `lastmodified` |

Runs of capital letters are treated differently. For the name `URLValue`, `SNAKE_CASE` gives `urlvalue`, and `KEBAB_CASE` and `LOWER_DOT_CASE` give `url-value` and `url.value`. A name that is already lower case is not changed by the separator strategies.

Pass the strategy to `PersistenceServiceFactory.create`, before the package names:

<!-- snippet: NamingExamples.java#strategy -->
```java
final PersistenceService service = PersistenceServiceFactory.create(
    firestore,
    PropertyNamingStrategies.SNAKE_CASE,
    "io.github.bgizdov.firestore.mapper.examples.entity");
```

With `SNAKE_CASE`, a `displayName` field is stored as `display_name`, and it is read back from `display_name`. Writing a whole entity (`create`, `set`, `setOverwrite`) uses the stored name. Queries that name a field with an `Attribute`, such as `Person_.lastModified`, are translated to the stored name. `updateFields(path, Map)` translates the top-level keys of the map.

### Places that do not use the strategy

Some places use the text you pass, and never the strategy:

- `where*` and `orderBy*` methods that take a `String` field name do not translate it.
- `select(String...)` does not translate the names.
- `updateFields(path, field, value)` does not translate the field.
- A `ValuePath` is written as given, so pass the stored names.

Everything that takes an `Attribute` uses the stored name: `set(SetAttribute)`, `update(UpdateAttribute)` and `remove(RemoveAttribute)`, in the service, in batches and in transactions, `set(entity, attribute)`, `select(Attribute...)`, `where*` and `orderBy*`. This holds for the field name, for the field of a map attribute (the map key is kept as you give it) and for the update-time field that `set(SetAttribute)` and `update(UpdateAttribute)` write. Documents written by 2.0.0 attribute-based writes under a naming strategy may hold stray keys under the Java name, such as `displayName` or `lastModified`; 2.1.0 no longer writes or reads them, and you can remove them with `updateFields` and `FieldValue.delete()`. See [querying](querying.md), [writing](writing.md), [transactions and batches](transactions-and-batches.md) and [known behaviours](known-behaviours.md).

## Collection prefix

The prefix goes in front of the collection name from `@Entity`. With the prefix `fu_`, the `person` collection is stored as `fu_person`.

<!-- snippet: NamingExamples.java#prefix -->
```java
final PersistenceService service = PersistenceServiceFactory.create(
    firestore,
    "fu_",
    PropertyNamingStrategies.SNAKE_CASE,
    "io.github.bgizdov.firestore.mapper.examples.entity");
```

The prefix applies to top-level collections and to writes that name a document by its keys, such as `SetAttribute` and `RemoveAttribute`. For a sub-collection of a child declared with `@Parent(X.class)`, only the sub-collection name gets the prefix: the document is written to `person/p1/fu_employee/e1`, and the parent `person` keeps its name. `subCollection` reads that same path: `collection(Person.class).withId("p1").subCollection(Employee.class)` queries `person/p1/fu_employee`, even though `collection(Person.class)` alone queries `fu_person`. A child that names its parent by a literal collection, such as `@Parent(collection = "fu_person")`, is written to that literal path, `fu_person/p1/fu_employee/e1`, and `subCollection` reads it there, as before. `subCollection(String, Class)` appends the collection you pass to the queried path as given, with no prefix handling. `QueryBuilder.withKeys(...)` with `findById` builds the same path, and a collection-group query on `Employee` uses the prefixed name `fu_employee`. The parent segment staying unprefixed may change in 3.0. See [known behaviours](known-behaviours.md) and [sub-collections](sub-collections.md).

There is no factory method for a prefix without a strategy. Use `PropertyNamingStrategies.NONE` for the strategy.

## One setting for the whole JVM

The strategy and the prefix are not kept per service. They are kept in one shared object, so each call to `PersistenceServiceFactory.create` that passes a strategy or a prefix changes them for every service in the JVM.

- The factory methods without a strategy or prefix leave the earlier values in place.
- Set both once, at start-up, before the first read or write.
- The strategy is captured when the mapping of a class is built, on first use. The mapping is then cached, so a later change of strategy does not reach classes that were already used. Writes that take an `Attribute` use the names of that cached mapping too, so they always match what `set(entity)` writes for the class.
- The prefix is read on every call, so a changed prefix applies at once.
- A JVM cannot use two strategies, or two prefixes, at the same time.
