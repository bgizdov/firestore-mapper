# firestore-mapper

A JPA-style object mapper for Google Cloud Firestore. You annotate plain Java classes, write a small metadata class by hand for each one, and use a `PersistenceService` to create, update, query, delete, and run transactions and batches. It supports sub-collections, partial field updates, and polymorphic documents.

## Maven dependency

```xml
<dependency>
    <groupId>io.github.bgizdov</groupId>
    <artifactId>firestore-mapper</artifactId>
    <version>2.2.0</version>
</dependency>
```

The library does not bring `google-cloud-firestore` with it. Your application must declare it, for example through the `libraries-bom`.

## Requirements

- Java 17+
- `libraries-bom` 26.37.0 to 26.94.0 (built against 26.94.0) - use a current one, older versions carry known vulnerabilities

## Example

An entity (`@Data` is Lombok and generates the getters and setters; the library does not need Lombok, plain getters and setters work):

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

Its metadata class, used to refer to fields in queries and updates:

<!-- snippet: Person_.java#metadata -->
```java
@Metadata(Person.class)
public class Person_ {

    public static volatile Attribute<Person, String> personId;
    public static volatile Attribute<Person, String> name;
    public static volatile Attribute<Person, Integer> age;
    public static volatile Attribute<Person, Date> created;
    public static volatile Attribute<Person, Date> lastModified;
}
```

Create the service, save a document, and run a query:

<!-- snippet: QuickStart.java#quickstart -->
```java
final Firestore firestore = FirestoreOptions.getDefaultInstance().getService();
final PersistenceService service = PersistenceServiceFactory.create(firestore, "io.github.bgizdov.firestore.mapper.examples.entity");

final Person person = new Person();
person.setName("Rohit");
person.setAge(30);
service.create(person);

final List<Person> adults = service.find(QueryBuilder.collection(Person.class).whereGreaterThan(Person_.age, 18));
System.out.println(adults);
```

The second argument of `PersistenceServiceFactory.create` is the package that holds your entities and metadata classes. More examples, including sub-collections, transactions and batches, are in `firestore-mapper-examples`.

## Documentation

The [docs](docs/README.md) folder holds the guides. To move from jFirebase, see [docs/migrating-from-jfirebase.md](docs/migrating-from-jfirebase.md).

## Build and test

```bash
./mvnw verify               # unit tests and Firestore emulator integration tests; needs Docker
./mvnw verify -DskipITs     # unit tests only; no Docker
```

## Type resolvers

`@JsonTypeInfo`/`@JsonSubTypes` can only look at one property. To decide the concrete class from several fields, annotate the declared class with `@TypeResolver` and implement `DocumentTypeResolver` (public no-argument constructor, one cached instance per resolver class):

<!-- snippet: Shape.java#shape -->
```java
@TypeResolver(ShapeResolver.class)
public class Shape {
}
```

<!-- snippet: ShapeResolver.java#resolver -->
```java
public class ShapeResolver implements DocumentTypeResolver {
    public Class<?> resolve(Map<String, Object> values) {
        return "round".equals(values.get("kind")) ? Circle.class : null; // null = Shape itself
    }
}
```

The returned class must be `Shape` or a subclass. The annotation takes precedence over `@JsonSubTypes` on the same class.

The map keys are the stored Firestore field names (before naming-strategy translation). A resolver for a concrete base class should return a concrete fallback class rather than `null` if base instances must be writable. Reading a subclass directly keeps that subclass, even though the annotation is inherited.

## BigDecimal

A `BigDecimal` property is stored as a Firestore double when converting it to a double and back gives the same number, so `12.5` and `0.1` are stored. Otherwise saving throws an exception naming the value.

## Licence

GPL-3.0. See [LICENSE](LICENSE).

Forked from jFirebase by Kumar Rohit (github.com/kuros/jFirebase)

Not affiliated with or endorsed by Google.
