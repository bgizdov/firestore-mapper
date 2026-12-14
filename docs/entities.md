# Entities

An entity is a plain Java class, or a record, that maps to one Firestore collection. `create` and `findById` work with the entity alone. To name fields in queries, in attribute-based `set`, `update` and `remove`, or in `MapAttribute` operations, you use its metadata class, which the annotation processor generates (see [metadata classes](#metadata-classes)).

## `@Entity` and the collection name

`@Entity` takes the collection name. Put it on every class you want to store:

<!-- snippet: Person.java#entity -->
```java
@Data
@Entity("person")
public class Person {

    @Id
    private String personId;
    private String name;
    private Integer age;

    @CreateTime
    private Date created;
    @UpdateTime
    private Date lastModified;
}
```

`Person` is stored in the collection `person`.

`@Entity` is not inherited. A subclass of an entity must carry its own `@Entity`, or the library rejects it with an `EntityDeclarationException`:

<!-- snippet: Car.java#car -->
```java
@Data
@EqualsAndHashCode(callSuper = true)
@Entity("car")
public class Car extends Vehicle {

    private Integer doors;
}
```

`Car` is stored in the collection `car`, not in `vehicle`:

<!-- snippet: EntityExamples.java#create-car -->
```java
final Car car = new Car();
car.setPlate("CB 1234 AB");
car.setDoors(4);
service.create(car); // stored in "car", because Car has its own @Entity
```

## `@Id`

Mark one field with `@Id`. Its value is the document id. When you call `create` with no id (`null`), the library generates one, sets it on the returned entity and stores it in the document's `@Id` field too. When you set the id yourself, it is used as is:

<!-- snippet: EntityExamples.java#own-id -->
```java
final Audit audit = new Audit();
audit.setId("2026-12-08-review");
final Audit created = service.create(audit);
```

A class may have only one `@Id` field.

## `@CreateTime` and `@UpdateTime`

The library fills these fields for you. `@CreateTime` is set when the document is created, by `create`. On `create` both fields get the same time. `set` does not set it: it writes the create time only if the entity carries one, so a stored one is kept (see [writing](writing.md#sett)).

The field type can be `Date` or `LocalDateTime`. `Person` above uses `Date`. `Audit` uses `LocalDateTime`:

<!-- snippet: Audit.java#audit -->
```java
@Data
@Entity("audit")
public class Audit {

    @Id
    private String id;

    @CreateTime
    private LocalDateTime createdAt;
    @UpdateTime
    private LocalDateTime updatedAt;

    @Temporal(TemporalType.DATE)
    private Date day;
    @Temporal(TemporalType.LOCAL_DATE)
    private LocalDate reviewDate;

    @Transient
    private String note;
    private transient String cache;
}
```

## `@Temporal`

`@Temporal` chooses how a date field is stored. `TemporalType.DATE` keeps a `Date` as a day, with the time cut off. `TemporalType.LOCAL_DATE` stores a `LocalDate`. `TemporalType.LOCAL_DATE_TIME` does the same for a `LocalDateTime`. The `Audit` sample above uses the first two.

## `@Version` and `@Convert`

`@Version` on an `Instant` or `Timestamp` field turns on optimistic locking for the entity. The field holds the document's update time. It is never stored, so the `Attribute` forms of `where*`, `orderBy`, `select` and `Aggregation.sum`/`average` reject it with an `IllegalArgumentException("version is the @Version of Account and is not stored")`, with your field and class names. The declaration is rejected with an `EntityDeclarationException` if the field has another type, if the class has two `@Version` fields, or if the field also carries `@Id`, `@UpdateTime`, `@CreateTime` or `@Convert`. See [writing](writing.md#version-optimistic-locking).

`@Convert(MyConverter.class)` on a field stores it through your own converter. See [types and polymorphism](types-and-polymorphism.md#convert-your-own-converter).

## `@Transient` and `transient`

A field marked `@Transient` is not stored. A field with the Java `transient` modifier is not stored either. `Audit.note` and `Audit.cache` stay in memory only.

## Records as entities

A record can be an entity. Put the annotations on its components; each one works as it does on a class field (`@Id`, `@Parent`, `@IdReference`, `@CreateTime`, `@UpdateTime`, `@Version`, `@Temporal`, `@Transient` and `@Convert`). Every component except a `@Transient` one is stored. It is written from its accessor and read through the canonical constructor, and the naming strategy applies to the component names. The canonical constructor must accept `null` for the id, time and version components, and for any stored component that may be missing from the document, because a missing component is read as `null` (or `0` or `false` for a primitive).

<!-- snippet: Review.java#review -->
```java
@Entity("review")
public record Review(
        @Id String reviewId,
        String text,
        Integer stars,
        @CreateTime Date created,
        @UpdateTime Date updated) {

    public Review withText(final String newText) {
        return new Review(reviewId, newText, stars, created, updated);
    }
}
```

A record cannot be changed, so a write never changes the record you pass. `create` returns a new record, with the id, both times and, for a versioned record, the version. Keep the one it returns:

<!-- snippet: EntityExamples.java#create-record -->
```java
final Review draft = new Review(null, "Clear and short", 5, null, null);
final Review created = service.create(draft); // a new record: draft still has no id
final String generatedId = created.reviewId();
```

`set`, `setOverwrite` and `set(entity, attribute)` return a `WriteResult` as for a class. `set` and `setOverwrite` stamp the times only into the written document. `set(entity, attribute)` writes just that one field, so the update time is not written unless the attribute is the update time itself:

<!-- snippet: EntityExamples.java#set-record -->
```java
final Review edited = created.withText("Clear, short and correct");
service.set(edited); // writes a new update time; edited keeps the one it had
```

- On a read, the `@Id` component gets the document id and a `@Version` component the document's update time, as for a class.
- A versioned record keeps the version it was read or created with. After a `set`, that version is stale, so writing the same record again throws an `OptimisticLockException`. Read it again before its next write. See [writing](writing.md#version-optimistic-locking).
- A batch `create` returns the record with its id and both times. The version only exists after the commit, so a versioned record created in a batch has none: read it before a versioned write. See [transactions and batches](transactions-and-batches.md#create-and-update-times).
- The `EntityHelper` setters (`setId`, `setCreateTime`, `setUpdateTime` and `setVersion`) throw an `UnsupportedOperationException("record entities are immutable")` for a record. Its getters work as for a class.

The processor generates `Review_`, with one attribute per component, and you use it as for a class:

<!-- snippet: EntityExamples.java#query-record -->
```java
final List<Review> fiveStars = service.find(collection(Review.class).whereEqualTo(Review_.stars, 5));
```

A record that is a nested value of an entity, rather than an entity, follows other rules; see [types and polymorphism](types-and-polymorphism.md#records).

## Metadata classes

A metadata class holds one attribute per entity field, such as `Book_.publishedYear`. You pass attributes to queries and to attribute-based writes.

### Generated by the processor

With `firestore-mapper-processor` on the compiler's processor path (see [getting started](getting-started.md#add-the-annotation-processor)), every `@Entity` class or record gets a metadata class at compile time, in the same package. Its name is the entity's name plus `_`: `Book` gets `Book_`, a nested `Outer.Inner` gets `Outer_Inner_`.

- Every non-static field declared on the entity gets an attribute, in declaration order. That includes `@Id`, `@Parent`, `@CreateTime`, `@UpdateTime`, `@Version`, `@Convert` and transient fields. The library still rejects at run time what it rejects today, such as a `@Version` attribute in a query.
- A record gets one attribute per component, in component order.
- A `Map<String, V>` field gets a `MapAttribute<Entity, String, V>`. Any other field gets an `Attribute<Entity, FieldType>`, with primitives boxed (`int` becomes `Integer`).
- Inherited fields get no attribute, because an attribute belongs to the class that declares the field. `Car` above inherits `id` and `plate` from `Vehicle`, so `Car_` has only `doors`.
- Each attribute is `public static final`. The class fills them itself when it is first used, so `PersistenceServiceFactory.create(firestore)` needs no packages and nothing is registered.
- A `private` entity class, or one nested in a `private` class, gets no metadata class, because the generated class could not refer to it. The processor warns instead. Make the class package-private or `public` to get one.
- A field whose type the metadata class cannot name, such as a `private` nested enum, gets an `Attribute<Entity, Object>`. Inside a type argument such a type, and a type variable of a generic entity, becomes `?` (`List<Status>` gets `List<?>`).

To use another suffix, pass `-Afirestore.mapper.metadataSuffix=Fields` to the compiler (Maven `<compilerArgs>`, Gradle `options.compilerArgs`). `Book` then gets `BookFields`.

The processor also reports entity mistakes that the library would otherwise find only at run time. They are reported on the class or field, so the IDE points at it. These are compile errors:

- `@Entity` on an interface or an enum.
- No `@Id` field on the class or its superclasses, or no `@Id` component on the record.
- More than one `@Id`, `@Parent`, `@CreateTime` or `@UpdateTime` field.
- `@Parent` or `@IdReference` with neither a class nor a `collection`, or with a class that has no `@Entity`.
- In a hand-written metadata class, a field of type `Attribute` that is not a field of the entity, and a field named like an entity field that is not an `Attribute`. The first can fail when the class is first used; a constant that is not an `Attribute` causes no failure but is reported as a mistake.
- On a record, a component type the mapper does not store: `char` or `Character`, an array, a collection other than a `List`, or a map whose keys are not `String`. Such a component is stored, so the record would fail on its first write. `@Transient` and `@Convert` components are not checked.

These are warnings, because the code can still work:

- The same field types on a class. Transient and `@Convert` fields are not checked. A field without a getter is never written, so such an entity can work today.
- In a hand-written metadata class, a static `Attribute` field that is not `final`. That is the shape 2.x classes had, and nothing fills it any more.

### Written by hand

You can write a metadata class yourself, with or without the processor. Name it after the entity with a trailing underscore, such as `Audit_`, and annotate it with `@Metadata(Audit.class)`. Each field is `public static final` and is initialized with `Attributes.attribute`, the same call the generated classes make. Nothing scans for the class and nothing needs to be called at start-up: the attributes exist as soon as the class is used.

If a class with the generated name already exists, in your sources or on the class path, the processor keeps it, generates nothing, and warns, naming both classes. You can move one entity at a time: delete the hand-written class and the next build generates one.

<!-- snippet: Audit_.java#audit-metadata -->
```java
@Metadata(Audit.class)
public final class Audit_ {

    public static final Attribute<Audit, String> id = Attributes.attribute(Audit.class, "id");
    public static final Attribute<Audit, LocalDateTime> createdAt = Attributes.attribute(Audit.class, "createdAt");
    public static final Attribute<Audit, LocalDateTime> updatedAt = Attributes.attribute(Audit.class, "updatedAt");
    public static final Attribute<Audit, Date> day = Attributes.attribute(Audit.class, "day");
    public static final Attribute<Audit, LocalDate> reviewDate = Attributes.attribute(Audit.class, "reviewDate");
}
```

Rules:

- Each field is `public static final`, filled by `Attributes.attribute(Entity.class, "field")`, or by `Attributes.mapAttribute` for a `Map` field. The generic type parameters are yours to write, as in the generated classes.
- The string is the name of a field of the entity, declared on the entity class itself, not inherited and not static. `Attributes.attribute` throws a `MetadataException` for any other name. It runs in the static initializer of your class, so the failure shows up when the class is first used (as an `ExceptionInInitializerError`, then a `NoClassDefFoundError` on later uses). The processor reports the same mistakes at compile time when it can.
- A field of the entity that you do not use in queries or updates may be left out. `Audit_` has no field for `note` or `cache`.
- Constants that are not attributes, such as `public static final String COLLECTION = "audit";`, may sit in the class. The processor leaves them alone, unless a constant has the name of an entity field.
- A coverage tool such as JaCoCo may add its own fields to the class. They do no harm.
- A class that declares its fields `public static volatile Attribute<...> x;` without an initializer is the shape 2.x filled with a scan. 3.0 does not fill it: the attribute is `null`, and the first use throws a `NullPointerException` that says the metadata class is not filled. Give each field an initializer and make it `final`. The processor warns about every such field.

For a `Map` field, use `MapAttribute<Entity, KeyType, ValueType>`:

<!-- snippet: Employee_.java#employee-metadata -->
```java
@Metadata(Employee.class)
public final class Employee_ {

    public static final Attribute<Employee, String> employeeId = Attributes.attribute(Employee.class, "employeeId");
    public static final Attribute<Employee, String> personId = Attributes.attribute(Employee.class, "personId");
    public static final Attribute<Employee, Date> joiningDate = Attributes.attribute(Employee.class, "joiningDate");
    public static final Attribute<Employee, Integer> salary = Attributes.attribute(Employee.class, "salary");
    public static final MapAttribute<Employee, String, String> phoneNumbers =
            Attributes.mapAttribute(Employee.class, "phoneNumbers");
    public static final Attribute<Employee, Date> modifiedDate = Attributes.attribute(Employee.class, "modifiedDate");
}
```

`phoneNumbers` is a `Map<String, String>` in `Employee`:

<!-- snippet: Employee.java#employee -->
```java
@Data
@Entity("employee")
public class Employee {

    @Id
    private String employeeId;

    @Parent(Person.class)
    private String personId;

    private Date joiningDate;
    private Integer salary;
    private Map<String, String> phoneNumbers;

    @UpdateTime
    private Date modifiedDate;
}
```

`@Parent` puts `Employee` in a sub-collection of `Person`. See [sub-collections](sub-collections.md).
