# Entities

An entity is a plain Java class that maps to one Firestore collection. `create` and `findById` work with the entity alone. Write a metadata class by hand when you need to name fields in queries, in attribute-based `set`, `update` and `remove`, or in `MapAttribute` operations.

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

Mark one field with `@Id`. Its value is the document id. When you call `create` with no id (`null`), the library generates one and sets it on the returned entity. When you set the id yourself, it is used as is:

<!-- snippet: EntityExamples.java#own-id -->
```java
final Audit audit = new Audit();
audit.setId("2026-12-08-review");
final Audit created = service.create(audit);
```

A class may have only one `@Id` field.

## `@CreateTime` and `@UpdateTime`

The library fills these fields for you. `@CreateTime` is set when the document is created. On `create` both fields get the same time.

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

## Metadata classes

Write a metadata class for each entity whose fields you name in queries or updates. Name it after the entity with a trailing underscore, such as `Audit_`. The name is only a convention. The library finds the class by its `@Metadata(Audit.class)` annotation.

<!-- snippet: Audit_.java#audit-metadata -->
```java
@Metadata(Audit.class)
public class Audit_ {

    public static volatile Attribute<Audit, String> id;
    public static volatile Attribute<Audit, LocalDateTime> createdAt;
    public static volatile Attribute<Audit, LocalDateTime> updatedAt;
    public static volatile Attribute<Audit, Date> day;
    public static volatile Attribute<Audit, LocalDate> reviewDate;
}
```

Rules:

- Each field is `public static volatile`.
- Its name is the name of a field of the entity.
- Its type is `Attribute<Entity, FieldType>`.
- A field of the entity that you do not use in queries or updates may be left out. `Audit_` has no field for `note` or `cache`.
- A field that is not an `Attribute` is rejected. The library throws an exception when the service is created. Do not put helper constants in a metadata class. A coverage tool that adds fields to classes, such as JaCoCo, is rejected the same way (its added field is not mapped); exclude metadata classes from instrumentation (see [known behaviours](known-behaviours.md)).
- The fields must be declared on the entity class itself, not inherited. `Car` above inherits `id` and `plate` from `Vehicle`, so `Car_` can have an attribute for `doors` but not for `id` or `plate`.

For a `Map` field, use `MapAttribute<Entity, KeyType, ValueType>`:

<!-- snippet: Employee_.java#employee-metadata -->
```java
@Metadata(Employee.class)
public class Employee_ {

    public static volatile Attribute<Employee, String> employeeId;
    public static volatile Attribute<Employee, String> personId;
    public static volatile Attribute<Employee, Date> joiningDate;
    public static volatile Attribute<Employee, Integer> salary;
    public static volatile MapAttribute<Employee, String, String> phoneNumbers;
    public static volatile Attribute<Employee, Date> modifiedDate;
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

The factory scans the packages you give it, so keep entities and metadata classes under those packages. See [getting started](getting-started.md).
