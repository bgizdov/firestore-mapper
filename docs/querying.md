# Querying

Reads go through `PersistenceService` and a query builder. You start a `QueryBuilder` for an entity class, add conditions, and pass it to `find`, `findById`, `findSnapshotById`, `count` or `sum`. The samples use `Person` and `Employee` from [entities](entities.md), which also explains the metadata classes `Person_` and `Employee_` used by the attribute-based methods.

The `where*`, `orderBy*`, `limit`, `offset`, cursor and `select` calls change the builder and return the same one. `withId`, `withPath`, `subCollection` and `resultType` return a new builder that does not carry the conditions added so far, so call them first. Conditions are applied to the Firestore query in the order you add them.

## Starting a query

| Method | Builds a query on |
| --- | --- |
| `QueryBuilder.collection(Class)` | the collection of the entity class |
| `QueryBuilder.collection(String, Class)` | the collection at the given path, mapped to the given class |
| `QueryBuilder.collectionGroup(Class)` and `collectionGroup(String, Class)` | a collection group, see [sub-collections](sub-collections.md) |
| `subCollection(Class)` and `subCollection(String, Class)` | a sub-collection of the current path |
| `withId(String)` | one document, for `findById` and `findSnapshotById` |
| `withPath(String)` | the current path with the given text appended |
| `QueryBuilder.withKey(Attribute, value)` and `withKeys(List<AttributeValue>)` | one document, found from attribute values, see [Querying with keys](#querying-with-keys) |
| `resultType(Class)` | the same path, mapped to another class |

## `find`

`find` runs the query and returns a `List` of mapped entities. The id is set on each one. With no conditions it returns every document in the collection.

<!-- snippet: QueryingExamples.java#find-all -->
```java
final List<Person> everyone = service.find(collection(Person.class));
```

If Firestore reports an error, `find` throws a `PersistenceException`.

## `findById` and `findSnapshotById`

Use `withId` to name the document. `findById` returns an `Optional` of the entity. It is empty if the document does not exist.

<!-- snippet: QueryingExamples.java#find-by-id -->
```java
final Optional<Person> person = service.findById(collection(Person.class).withId("p1"));
```

`findSnapshotById` returns the Firestore `DocumentSnapshot` instead. It is empty if the document has no data. You need a snapshot for the `startAfter` cursor below.

<!-- snippet: QueryingExamples.java#find-snapshot -->
```java
final Optional<DocumentSnapshot> snapshot =
    service.findSnapshotById(collection(Person.class).withId("p1"));
```

Both methods read the path of the builder. Conditions added to the builder are not used by them. A failure reported by Firestore is wrapped in a `PersistenceException`.

## Conditions

Each `where*` method adds one condition. When there are several, a document must match all of them. Most methods come in two forms. One takes an `Attribute` from a metadata class, for example `Person_.age`. The other takes the field name as a `String`. `whereEqualTo` and `whereNotEqualTo` have a third form for map fields.

| Method | Firestore operator | Forms |
| --- | --- | --- |
| `whereEqualTo` | `==` | `Attribute`, `String`, `MapAttribute` with a key |
| `whereNotEqualTo` | `!=` | `Attribute`, `String`, `MapAttribute` with a key |
| `whereGreaterThan` | `>` | `Attribute`, `String` |
| `whereGreaterThanOrEqualTo` | `>=` | `Attribute`, `String` |
| `whereLessThan` | `<` | `Attribute`, `String` |
| `whereLessThanOrEqualTo` | `<=` | `Attribute`, `String` |
| `whereArrayContains` | `array-contains` | `Attribute`, `String` |
| `whereArrayContainsAny` | `array-contains-any` | `Attribute`, `String` |
| `whereIn` | `in` | `Attribute`, `String` |
| `whereNotIn` | `not-in` | `Attribute`, `String` |
| `where(Filter)` | the filter you pass | `Filter` |

<!-- snippet: QueryingExamples.java#where-attribute -->
```java
final List<Person> adults = service.find(
    collection(Person.class)
        .whereGreaterThanOrEqualTo(Person_.age, 18)
        .whereLessThan(Person_.age, 65));
```

In the `Attribute` form of the comparison methods, `whereEqualTo` and `whereNotEqualTo`, the value must have the type of the attribute. `whereIn` and `whereNotIn` take a `List` of that type. `whereArrayContains` takes one element to look for, as an `Object`. `whereArrayContainsAny` takes a `List<Object>` of elements.

<!-- snippet: QueryingExamples.java#where-in -->
```java
final List<Person> found = service.find(
    collection(Person.class).whereIn(Person_.name, Arrays.asList("Ada", "Bob")));
```

The `String` form takes the field name as stored in Firestore.

<!-- snippet: QueryingExamples.java#where-string -->
```java
final List<Person> found = service.find(collection(Person.class).whereEqualTo("name", "Ada"));
```

The `Attribute` form translates the attribute name with the configured property naming strategy. The `String` form does not translate the name. See [naming and prefix](naming-and-prefix.md).

### Map fields

`Employee` has a `@Parent`, so its documents are in sub-collections and the sample uses a collection group (see [sub-collections](sub-collections.md)). For a map field, `whereEqualTo` and `whereNotEqualTo` take the `MapAttribute`, a key and a value. They filter on the field `<field>.<key>`.

<!-- snippet: QueryingExamples.java#where-map -->
```java
final List<Employee> found = service.find(
    collectionGroup(Employee.class).whereEqualTo(Employee_.phoneNumbers, "home", "555-0100"));
```

### Filters

`where(Filter)` takes a Firestore `Filter`. Use it for `or` conditions and for nesting `and` inside `or`. Field names inside a `Filter` are plain strings and are passed on as they are.

<!-- snippet: QueryingExamples.java#where-filter -->
```java
final Filter filter = Filter.or(
    Filter.equalTo("name", "Ada"),
    Filter.and(Filter.equalTo("name", "Bob"), Filter.greaterThan("age", 20)));
final List<Person> found = service.find(collection(Person.class).where(filter));
```

## Indexes

On a real Firestore project some queries need an index. The map filter above runs as a collection-group query and needs a collection-group index on the field. The `Filter.or(...)` sample needs a composite index on `name` and `age`. A collection-group query such as the one in [Sub-collections and collection groups](#sub-collections-and-collection-groups) needs a collection-group index on the field it filters. When an index is missing, the SDK error message contains a link that creates it. The Firestore emulator does not check indexes, so a query can work in tests and fail on a real project.

## Ordering

`orderBy` sorts ascending and `orderByDesc` sorts descending. Each has an `Attribute` form and a `String` form. The `Attribute` form uses the naming strategy.

<!-- snippet: QueryingExamples.java#order-by -->
```java
final List<Person> oldestFirst = service.find(collection(Person.class).orderByDesc(Person_.age));
```

## `limit` and `offset`

`limit` caps the number of documents returned. `offset` skips that many documents first.

<!-- snippet: QueryingExamples.java#limit-offset -->
```java
final List<Person> page = service.find(
    collection(Person.class).orderBy(Person_.age).offset(20).limit(10));
```

Firestore bills a read for every document that `offset` skips. For paging through a large collection, use a cursor instead.

## Cursors

Cursors start or end the result at a position in the sort order. Add `orderBy` before the cursor, as the samples do.

| Method | Position |
| --- | --- |
| `startAt(Object...)` | starts at the values, including them |
| `startAfter(Object...)` | starts after the values |
| `endAt(Object...)` | ends at the values, including them |
| `endBefore(Object...)` | ends before the values |
| `startAfter(DocumentSnapshot)` | starts after the document of the snapshot |

<!-- snippet: QueryingExamples.java#cursor-value -->
```java
final List<Person> older = service.find(
    collection(Person.class).orderBy(Person_.age).startAfter(36));
```

Only `startAfter` has a `DocumentSnapshot` form. To read the next page, keep the last document of the previous page, load its snapshot with `findSnapshotById` and pass it to `startAfter`.

<!-- snippet: QueryingExamples.java#cursor-snapshot -->
```java
final DocumentSnapshot last = service
    .findSnapshotById(collection(Person.class).withId(lastSeenId))
    .orElseThrow(() -> new IllegalStateException("No such person: " + lastSeenId));
final List<Person> nextPage = service.find(
    collection(Person.class).orderBy(Person_.age).startAfter(last).limit(10));
```

## Selecting fields

`select` returns only the fields you name. The other fields of the entity stay `null`. The id is still set. `select` has an `Attribute` form and a `String` form.

<!-- snippet: QueryingExamples.java#select -->
```java
final List<Person> names = service.find(
    collection(Person.class).select(Person_.name).orderBy(Person_.name));
```

The `Attribute` form uses the attribute name as it is, without the naming strategy. If you use a naming strategy, check that the stored field name matches, or pass the stored name as a `String`.

## `count`

`count` returns a `long`. It uses a Firestore count aggregation over the query.

<!-- snippet: QueryingExamples.java#count -->
```java
final long adults = service.count(collection(Person.class).whereGreaterThan(Person_.age, 30));
```

## `sum`

`sum(query, field)` sums a numeric field over the matching documents. The field is a `String` and is used as it is. The return type is `Object`. For an `Integer` field such as `Person.age` the result is a `Long`.

<!-- snippet: QueryingExamples.java#sum -->
```java
final Object totalAge = service.sum(collection(Person.class), "age");
```

`count` and `sum` wrap a Firestore failure in a `PersistenceException`.

## Querying with keys

`QueryBuilder.withKeys` builds a query for one document from attribute values. You give the id and, for an entity with a `@Parent`, the parent id. The builder works out the document path from them, so you do not write it by hand. The result type is the class that declares the first attribute. `QueryBuilder.withKey` does the same with one attribute and one value.

<!-- snippet: QueryingExamples.java#with-keys -->
```java
final QueryBuilder<Employee> query = QueryBuilder.withKeys(
    AttributeValue.with(Employee_.employeeId, "e1")
        .with(Employee_.personId, "p1")
        .build());
final Optional<Employee> employee = service.findById(query);
```

`withKeys` throws an `IllegalArgumentException` if the list is empty. If the entity has a `@Parent` and the parent id is not in the list, it fails with a `NullPointerException` before anything is sent. If the `@Id` or an `@IdReference` value is missing, it throws a `PersistenceException` whose cause names the field ("Id/IdReferences are required: personId").

## Sub-collections and collection groups

`subCollection` adds a sub-collection to the path. `collectionGroup` queries every collection with the entity's collection name, whatever its parent. Both are covered in [sub-collections](sub-collections.md).

<!-- snippet: QueryingExamples.java#collection-group -->
```java
final List<Employee> wellPaid = service.find(
    collectionGroup(Employee.class).whereGreaterThan(Employee_.salary, 1000));
```
