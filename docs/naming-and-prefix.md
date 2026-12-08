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

Some places use the Java field name or the text you pass, and never the strategy:

- **Attribute-based writes.** `set(SetAttribute)`, `update(UpdateAttribute)` and `remove(RemoveAttribute)` use the Java name of the attribute, in the service, in batches and in transactions. So does `set(entity, attribute)`, which only the service has. This holds for the field names, for the key of a map attribute and for the update-time field, which `set(SetAttribute)` and `update(UpdateAttribute)` write themselves.
- `select(Attribute)` sends the Java name.
- `where*` and `orderBy*` methods that take a `String` field name do not translate it.
- `updateFields(path, field, value)` does not translate the field.

Only a field whose name the strategy changes is affected. `name` and `age` are the same in Java and in `SNAKE_CASE`, so attribute-based writes to them are fine. For `displayName` or `lastModified` under `SNAKE_CASE`:

- `set(person, Person_.lastModified)` fails, because the write names `lastModified` while the stored data has `last_modified`.
- `set(SetAttribute)` and `update(UpdateAttribute)` on `displayName` add a new `displayName` key and leave `display_name` as it was. For the update-time field this means a second key next to the stored `last_modified`, which keeps its old value.
- `remove(RemoveAttribute)` on `displayName` deletes nothing, because there is no such key.
- A write to a map attribute lands under the Java name of the map. A query on that map uses the stored name, so it does not find the entry.

To write such a field, use `updateFields(path, Map)`, which translates the top-level keys, or `set(entity)`. In the other places pass the stored name. See [querying](querying.md), [writing](writing.md), [transactions and batches](transactions-and-batches.md) and [known behaviours](known-behaviours.md).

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

The prefix applies to top-level collections and to writes that name a document by its keys, such as `SetAttribute` and `RemoveAttribute`. For a sub-collection, only the sub-collection name gets the prefix: the document is written to `person/p1/fu_employee/e1`, and the parent `person` keeps its name. Reading it through `subCollection` (`collection(Person.class).withId("p1").subCollection(Employee.class)`) looks in `fu_person/p1/fu_employee` and finds nothing, because `collection(Person.class)` puts the prefix on the parent too. Two reads look where the document was written. `QueryBuilder.withKeys(...)` with `findById` builds the same path as the write, `person/p1/fu_employee/e1`. A collection-group query on `Employee` uses the prefixed name `fu_employee`. Both are read from the source and not covered by a test. Even so, do not use a prefix with sub-collection entities, so that every way of reading them agrees. See [known behaviours](known-behaviours.md) and [sub-collections](sub-collections.md).

There is no factory method for a prefix without a strategy. Use `PropertyNamingStrategies.NONE` for the strategy.

## One setting for the whole JVM

The strategy and the prefix are not kept per service. They are kept in one shared object, so each call to `PersistenceServiceFactory.create` that passes a strategy or a prefix changes them for every service in the JVM.

- The factory methods without a strategy or prefix leave the earlier values in place.
- Set both once, at start-up, before the first read or write.
- The strategy is captured when the mapping of a class is built, on first use. The mapping is then cached, so a later change of strategy does not reach classes that were already used.
- The prefix is read on every call, so a changed prefix applies at once.
- A JVM cannot use two strategies, or two prefixes, at the same time.
