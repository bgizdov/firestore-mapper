# Sub-collections

An entity can live in a sub-collection of another entity. `@Parent` and `@IdReference` tell the mapper which fields hold the ids of the documents above it. The mapper builds the document path from them.

## One level: `@Parent`

Put `@Parent(X.class)` on a `String` field that holds the id of the parent. A pet that belongs to a person looks like this (`Employee` from [entities](entities.md) is declared the same way):

<!-- snippet: Pet.java#parent -->
```java
@Parent(Person.class)
private String personId;
```

The document path is the parent's collection, the parent id, the entity's collection and the entity id. For an employee `e1` of person `p1` that is `person/p1/employee/e1`. With a collection prefix, every collection named by a class carries it, the parent's too: `fu_person/p1/fu_employee/e1`. See [naming and prefix](naming-and-prefix.md#collection-prefix). Children that 2.x stored under an unprefixed parent are moved by `PrefixedChildMover`; see [upgrading from 2.x](known-behaviours.md#move-the-data-of-prefixed-children).

<!-- snippet: SubCollectionExamples.java#create-child -->
```java
final Employee employee = new Employee();
employee.setEmployeeId("e1");
employee.setPersonId("p1"); // the parent id: stored at person/p1/employee/e1
employee.setSalary(1500);
final Employee created = service.create(employee);
```

The parent document does not have to exist. Creating the employee does not create `person/p1`.

You can name the parent collection instead of the class: `@Parent(collection = "parent-ref")`. For a child with collection `child` the path is `parent-ref/<parent id>/child/<id>`. A literal collection is used as given, with no prefix added. A `@Parent` with neither a class nor a collection is rejected with an `EntityDeclarationException`.

## Several levels: `@IdReference`

A deeper entity has one id field for each level above it. The field for the direct parent has `@Parent`. The field for each ancestor above it has `@IdReference`. `Timesheet` is a child of `Employee`, which is a child of `Person`:

<!-- snippet: Timesheet.java#timesheet -->
```java
@Data
@Entity("timesheet")
public class Timesheet {

    @Id
    private String timesheetId;

    @Parent(Employee.class)
    private String employeeId;

    @IdReference(Person.class)
    private String personId;

    private Integer hours;
}
```

The mapper follows the chain from the entity up. `Employee` has its own `@Parent(Person.class)`. The path runs from the top down:

<!-- snippet: SubCollectionExamples.java#create-grandchild -->
```java
final Timesheet timesheet = new Timesheet();
timesheet.setTimesheetId("t1");
timesheet.setEmployeeId("e1");
timesheet.setPersonId("p1"); // stored at person/p1/employee/e1/timesheet/t1
timesheet.setHours(38);
final Timesheet created = service.create(timesheet);
```

`@IdReference` can also name a collection instead of a class: `@IdReference(collection = "...")`.

`@Parent(X.class)` and `@IdReference(X.class)` may sit on the same field. The field counts once, as the parent.

### Declarations that do not work

Use `@Parent(X.class)`. This form looks reasonable but fails:

- A bare `@Parent` together with `@IdReference(X.class)` on the same field is rejected with an `EntityDeclarationException` ("Parent is missing either value/collection"). Write `@Parent(X.class)` instead.

## Reading sub-collection entities

A child entity is not in the top-level collection. `collection(Employee.class)` reads the collection `employee`, which holds none of them. Build the path from the parent with `subCollection`, or use a collection group.

<!-- snippet: SubCollectionExamples.java#query-sub-collection -->
```java
final List<Employee> employees = service.find(
    collection(Person.class).withId("p1").subCollection(Employee.class));
```

`subCollection` returns a query on the sub-collection, so you can add filters to it. To read one document, end with `withId`. The parent id field of a found entity holds the value read from the stored document.

<!-- snippet: SubCollectionExamples.java#find-child -->
```java
final Optional<Employee> employee = service.findById(
    collection(Person.class).withId("p1").subCollection(Employee.class).withId("e1"));
```

## Collection group queries

`collectionGroup` queries every collection with the entity's collection name, whatever the parent. It returns the entities of all parents at once.

<!-- snippet: SubCollectionExamples.java#query-group -->
```java
final List<Timesheet> all = service.find(collectionGroup(Timesheet.class));
```

Filters work on a group query as they do on `collection`; see [querying](querying.md). On a real project, a collection-group query that filters or orders on a field needs a collection-group index for that field. The SDK error message links to the page that creates it. The emulator does not check indexes, so see [querying](querying.md#indexes). See [sub-collections and collection groups](querying.md#sub-collections-and-collection-groups) for a filtered example.

## In transactions and batches

`Transaction.get` and `findById` take the same queries. See [transactions and batches](transactions-and-batches.md).
