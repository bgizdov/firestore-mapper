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

With `SNAKE_CASE`, a `displayName` field is stored as `display_name`, and it is read back from `display_name`. Queries that name a field with an `Attribute`, such as `Person_.lastModified`, are translated to the stored name. `updateFields(path, Map)` translates the top-level keys of the map.

Three things do not use the strategy:

- `select(Attribute)` ignores it.
- `where*` methods that take a `String` field name do not translate it.
- `updateFields(path, field, value)` does not translate the field.

Pass the stored name in those places. See [querying](querying.md) and [writing](writing.md). The update-time field is a different case: `set(SetAttribute)` and `update(UpdateAttribute)` write it under the Java name, and the stored field keeps its old value. This is described in [writing](writing.md) and [known behaviours](known-behaviours.md).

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

The prefix applies to top-level collections and to writes that name a document by its keys, such as `SetAttribute` and `RemoveAttribute`. For a sub-collection, only the sub-collection name gets the prefix: the document is written to `person/p1/fu_employee/e1`, and the parent `person` keeps its name. Reading it by its parent path (`collection(Person.class).withId("p1").subCollection(Employee.class)`) looks in `fu_person/p1/fu_employee` and finds nothing. For that reason, do not use a prefix with sub-collection entities. A collection-group query on `Employee` uses the prefixed name `fu_employee`, so it looks where the document was written; this is read from the source and not covered by a test. See [known behaviours](known-behaviours.md) and [sub-collections](sub-collections.md).

There is no factory method for a prefix without a strategy. Use `PropertyNamingStrategies.NONE` for the strategy.

## One setting for the whole JVM

The strategy and the prefix are not kept per service. They are kept in one shared object, so each call to `PersistenceServiceFactory.create` that passes a strategy or a prefix changes them for every service in the JVM.

- The factory methods without a strategy or prefix leave the earlier values in place.
- Set both once, at start-up, before the first read or write.
- The strategy is captured when the mapping of a class is built, on first use. The mapping is then cached, so a later change of strategy does not reach classes that were already used.
- The prefix is read on every call, so a changed prefix applies at once.
- A JVM cannot use two strategies, or two prefixes, at the same time.
