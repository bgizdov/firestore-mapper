# Querying

Reads go through `PersistenceService` and a query builder. You start a `QueryBuilder` for an entity class, add conditions, and pass it to `find`, `findById`, `findSnapshotById`, `count`, `sum`, `aggregate` or `page`. The samples use `Person` and `Employee` from [entities](entities.md), which also explains the metadata classes `Person_` and `Employee_` used by the attribute-based methods.

A query holds no settings: the service that runs it applies its own collection prefix and naming strategy, so one query object can run against several services (see [naming and prefix](naming-and-prefix.md#settings-belong-to-the-service)). The `where*`, `orderBy*`, `limit`, `offset`, cursor and `select` calls change the builder and return the same one. `withId`, `withPath`, `subCollection` and `resultType` return a new builder that does not carry the conditions added so far, so call them first. Conditions are applied to the Firestore query in the order you add them.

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

The `Attribute` form translates the attribute name with the naming strategy of the service that runs the query. The `String` form does not translate the name. See [naming and prefix](naming-and-prefix.md).

**Converted values.** If the field has [`@Convert`](types-and-polymorphism.md#convert-your-own-converter), the `Attribute` forms of the `where*` methods convert the value (each element for `whereIn`, `whereNotIn` and the array methods) to its stored type. The `String` forms, `where(Filter)`, the `MapAttribute` forms and the cursor values are not converted: pass the stored value there. A `BigDecimal` value in an `Attribute` form is sent as a double, by the exact-double rule of [BigDecimal](types-and-polymorphism.md#bigdecimal); 2.1.1 passed it through unconverted (see [upgrading from 2.1.1](known-behaviours.md#upgrading-from-211-to-22)).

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

Firestore bills a read for every document that `offset` skips. For paging through a large collection, use [pages](#pages) instead.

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

The `Attribute` form uses the stored name, so it follows the naming strategy. The `String` form sends the name as you give it, so pass the stored name there.

## `count`

`count` returns a `long`. It uses a Firestore count aggregation over the query.

<!-- snippet: QueryingExamples.java#count -->
```java
final long adults = service.count(collection(Person.class).whereGreaterThan(Person_.age, 30));
```

## `sum` by field name (deprecated)

`sum(query, field)` is deprecated since 3.0.0. It sums a numeric field over the matching documents. The field is a `String` and is used as it is, so it ignores the naming strategy, and the return type is `Object`. For an `Integer` field such as `Person.age` the result is a `Long`. Use the typed `sum(query, attribute)` below.

<!-- snippet: QueryingExamples.java#sum -->
```java
final Object totalAge = service.sum(collection(Person.class), "age");
```

`count` and `sum` wrap a Firestore failure in a `PersistenceException`. The typed `sum` below replaces it: it uses the naming strategy.

## Typed aggregations

`sum(query, attribute)` and `average(query, attribute)` take an `Attribute` and use its stored name, so they follow the naming strategy.

<!-- snippet: QueryingExamples.java#typed-aggregations -->
```java
final Number total = service.sum(collection(Person.class), Person_.age);
final Optional<Double> mean = service.average(collection(Person.class), Person_.age);
```

- `sum` returns a `Long` when every value is an integer, otherwise a `Double`. With no matching documents it is `0`.
- `average` is `Optional.empty()` when there is nothing to average.
- An attribute with `@Convert` is rejected with an `IllegalArgumentException`: its stored type need not be numeric. A `BigDecimal` attribute works, on the stored doubles.

`aggregate` runs several aggregations in one request, one to five distinct ones (Firestore's limit), otherwise it throws an `IllegalArgumentException`.

<!-- snippet: QueryingExamples.java#aggregate -->
```java
final Aggregation<Person, Long> count = Aggregation.count();
final Aggregation<Person, Number> sum = Aggregation.sum(Person_.age);
final Aggregation<Person, Optional<Double>> avg = Aggregation.average(Person_.age);
final AggregationResult result = service.aggregate(collection(Person.class), count, sum, avg);
final long n = result.get(count);
```

## Projections

`query.project(R.class)` reads only some fields, into a record. Each record component must be a stored property of the entity, found by name. `service.find(projection)` returns a `List<R>`. The record is a plain top-level one:

<!-- snippet: PersonSummary.java#summary -->
```java
public record PersonSummary(String name, Integer age) {
}
```

<!-- snippet: QueryingExamples.java#project -->
```java
final List<PersonSummary> found = service.find(
    collection(Person.class).orderBy(Person_.age).project(PersonSummary.class));
```

The query selects exactly the stored names of the components, so a projection replaces any `select` on the query. The query itself is not modified. A component that is the `@Id`, a transient field, the `@Version` or a `@Convert` property is rejected with an `IllegalArgumentException` that names the component and the entity. A projection can also be paged.

## Pages

`page(query, size)` returns a `Page` of the first `size` entities (`size` must be 1 or more). `page.getItems()` are the entities, `page.hasNext()` tells whether more follow, `page.next()` loads the next page (`NoSuchElementException` when there is none) and `page.nextPageToken()` is a string for the next page, empty on the last page.

<!-- snippet: QueryingExamples.java#pages -->
```java
final Page<Person> page = service.page(collection(Person.class).orderBy(Person_.age), 20);
// later, for example in the next HTTP request
final Page<Person> next = service.page(collection(Person.class).orderBy(Person_.age), 20, token);
```

- The query needs an explicit `orderBy`. `limit`, `offset` and the cursors are not allowed on it. Both fail with an `IllegalArgumentException`.
- The document id is added as a last ordering key, so equal values are never skipped or repeated. Collection-group queries work.
- You can order by the document id yourself with `orderBy("__name__")` or `orderByDesc("__name__")`. Then no extra key is added. Firestore allows no ordering after the document id. The emulator refuses a descending document-id scan with no filter (`Firestore does not support descending key scans`); check this against your own database before relying on `orderByDesc("__name__")` alone.
- If a `select` leaves out an ordering field, it is added to the selection.
- The query is built when you call `page`. Changing the `QueryBuilder` afterwards does not change `next()`.
- `hasNext` is known without an extra request. `page(projection, size)` and `page(projection, size, token)` page a projection.
- Reading a page fails with a `PersistenceException`, as `find` does. That includes a document that cannot be mapped and an ordering field whose stored value is a map or a list, which a token cannot hold; the message names the field. The checks on the query, the size and the token above throw `IllegalArgumentException` before anything is read.

**Page tokens.** A token is URL-safe Base64 without padding. It holds the ordering, the cursor values and the document path. It is not encrypted or signed, so a client can read and edit it. An edited token can only narrow the result: it is bound to the query's ordering and never carries the filters, which always come from your query. A token that cannot be decoded throws `IllegalArgumentException("Invalid page token")`. A token made for another ordering throws `IllegalArgumentException("Page token does not match the query's ordering")`. The messages do not echo the token.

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

`withKeys` throws an `IllegalArgumentException` if the list is empty. If the entity has a `@Parent` and the parent id is not in the list, it fails with a `NullPointerException` before anything is sent. If the `@Id` or an `@IdReference` value is missing, it throws a `PersistenceException` whose cause names the field ("Id/IdReferences are required: personId"). An entity without an `@Id` field throws an `EntityDeclarationException`. These checks run when `withKeys` is called; the path is built by the service that runs the query, with its prefix.

## Sub-collections and collection groups

`subCollection` adds a sub-collection to the path. `collectionGroup` queries every collection with the entity's collection name, whatever its parent. Both are covered in [sub-collections](sub-collections.md).

<!-- snippet: QueryingExamples.java#collection-group -->
```java
final List<Employee> wellPaid = service.find(
    collectionGroup(Employee.class).whereGreaterThan(Employee_.salary, 1000));
```
