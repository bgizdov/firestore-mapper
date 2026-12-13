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

Put the strategy in a `PersistenceConfig` and pass it to `PersistenceServiceFactory.create`:

<!-- snippet: NamingExamples.java#strategy -->
```java
final PersistenceService service = PersistenceServiceFactory.create(
    firestore,
    PersistenceConfig.builder()
        .namingStrategy(PropertyNamingStrategies.SNAKE_CASE)
        .build());
```

With `SNAKE_CASE`, a `displayName` field is stored as `display_name`, and it is read back from `display_name`. Writing a whole entity (`create`, `set`, `setOverwrite`) uses the stored name. Queries that name a field with an `Attribute`, such as `Person_.lastModified`, are translated to the stored name. `updateFields(path, Map)` and the key-based `updateFields(keys, Map)` translate the top-level keys of the map.

### Places that do not use the strategy

Some places use the text you pass, and never the strategy:

- `where*` and `orderBy*` methods that take a `String` field name do not translate it.
- `select(String...)` does not translate the names.
- `updateFields(path, field, value)` does not translate the field. The key-based `updateFields(keys, field, value)` does.
- A `ValuePath` is written as given, so pass the stored names.

Everything that takes an `Attribute` uses the stored name: `set(SetAttribute)`, `update(UpdateAttribute)` and `remove(RemoveAttribute)`, in the service, in batches and in transactions, `set(entity, attribute)`, `select(Attribute...)`, `where*` and `orderBy*`. This holds for the field name, for the field of a map attribute (the map key is kept as you give it) and for the update-time field that `set(SetAttribute)` and `update(UpdateAttribute)` write. Documents written by 2.0.0 attribute-based writes under a naming strategy may hold stray keys under the Java name, such as `displayName` or `lastModified`; 2.1.0 no longer writes or reads them, and you can remove them with `updateFields` and `FieldValue.delete()`. See [querying](querying.md), [writing](writing.md), [transactions and batches](transactions-and-batches.md) and [known behaviours](known-behaviours.md).

## Collection prefix

The prefix goes in front of the collection name from `@Entity`. With the prefix `fu_`, the `person` collection is stored as `fu_person`.

<!-- snippet: NamingExamples.java#prefix -->
```java
final PersistenceService service = PersistenceServiceFactory.create(
    firestore,
    PersistenceConfig.builder()
        .collectionPrefix("fu_")
        .namingStrategy(PropertyNamingStrategies.SNAKE_CASE)
        .build());
```

The prefix applies to every collection segment that comes from an entity class: the entity's own collection and each ancestor named by class, at any depth. A child declared with `@Parent(Person.class)` is written to `fu_person/p1/fu_employee/e1`, and a `Timesheet` under it to `fu_person/p1/fu_employee/e1/fu_timesheet/t1`, so the documents sit under the parents they belong to. Writes that name a document by its keys, such as `SetAttribute`, `RemoveAttribute` and the key-based `updateFields`, use the same paths. `subCollection` reads the path the write used: `collection(Person.class).withId("p1").subCollection(Employee.class)` queries `fu_person/p1/fu_employee`. `QueryBuilder.withKeys(...)` with `findById` builds the same path, and a collection-group query on `Employee` uses the prefixed name `fu_employee`.

A segment that is not named by a class is used as given, never prefixed. That covers a parent named by a literal collection, such as `@Parent(collection = "fu_person")`, which is written to `fu_person/p1/fu_employee/e1`, and the collection you pass to `subCollection(String, Class)` or `collection(String, Class)`. Include the prefix in those literals yourself. `updateFields(path, ...)` and `update(path, field, value)` take a literal path too; use the key-based overloads when you want the prefix applied. A 2.x app that stored children under the old, unprefixed parent path has to move them with `PrefixedChildMover`; see [moving the data](known-behaviours.md#move-the-data-of-prefixed-children).

## Settings belong to the service

Each service keeps its own strategy and prefix. Creating another service does not change them, so two services in one JVM can use different settings and read and write at the same time. A custom `PropertyNamingStrategy` should be one shared instance: the library caches the read mapping of a class per strategy instance, by identity, and never evicts it, so building a new strategy object for each `PersistenceConfig` grows that cache without bound.

A query holds no settings. The service that runs it applies its prefix to the collections named by entity classes and its strategy to the attributes, so one query object runs against both services:

<!-- snippet: NamingExamples.java#two-services -->
```java
final PersistenceService plain = PersistenceServiceFactory.create(firestore);
final PersistenceService prefixed = PersistenceServiceFactory.create(
    firestore,
    PersistenceConfig.builder()
        .collectionPrefix("fu_")
        .namingStrategy(PropertyNamingStrategies.SNAKE_CASE)
        .build());

final Query<Person> recent = collection(Person.class).orderByDesc(Person_.lastModified).limit(10);
final List<Person> fromPerson = plain.find(recent);      // person, ordered by lastModified
final List<Person> fromFuPerson = prefixed.find(recent); // fu_person, ordered by last_modified
```

The same holds for `withKeys`, projections, aggregations and pages. Batches and transactions use the settings of the service that opened them.
