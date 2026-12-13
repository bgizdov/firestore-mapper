# firestore-mapper

A JPA-style object mapper for Google Cloud Firestore. You annotate plain Java classes, let the annotation processor generate a metadata class for each one, and use a `PersistenceService` to create, update, query, delete, and run transactions and batches. It supports sub-collections, partial field updates, and polymorphic documents.

## Maven dependency

```xml
<dependency>
    <groupId>io.github.bgizdov</groupId>
    <artifactId>firestore-mapper</artifactId>
    <version>3.0.0</version>
</dependency>
```

The library does not bring `google-cloud-firestore` with it. Your application must declare it, for example through the `libraries-bom`.

Add the annotation processor to the compiler, with the same version as the library. It runs at compile time only. If you use Lombok, list it here too:

```xml
<plugin>
    <groupId>org.apache.maven.plugins</groupId>
    <artifactId>maven-compiler-plugin</artifactId>
    <configuration>
        <annotationProcessorPaths>
            <path>
                <groupId>io.github.bgizdov</groupId>
                <artifactId>firestore-mapper-processor</artifactId>
                <version>3.0.0</version>
            </path>
        </annotationProcessorPaths>
    </configuration>
</plugin>
```

Gradle setup is in [getting started](docs/getting-started.md#add-the-annotation-processor).

## Requirements

- Java 17+
- `libraries-bom` 26.37.0 to 26.94.0 (built against 26.94.0) - use a current one, older versions carry known vulnerabilities

## Example

An entity (`@Data` is Lombok and generates the getters and setters; the library does not need Lombok, plain getters and setters work):

<!-- snippet: Book.java#book -->
```java
@Data
@Entity("book")
public class Book {

    @Id
    private String bookId;
    private String title;
    private Integer publishedYear;
    private Map<String, String> notes;
}
```

The processor generates `Book_` next to it, with one attribute per field, such as `Book_.publishedYear`. Attributes name fields in queries and updates. Create the service, save a document, and run a query:

<!-- snippet: QuickStart.java#quickstart -->
```java
final Firestore firestore = FirestoreOptions.getDefaultInstance().getService();
final PersistenceService service = PersistenceServiceFactory.create(firestore);

final Book book = new Book();
book.setTitle("Dune");
book.setPublishedYear(1965);
service.create(book);

final List<Book> classics = service.find(QueryBuilder.collection(Book.class).whereLessThan(Book_.publishedYear, 1970));
System.out.println(classics);
```

Metadata classes fill themselves, so the factory needs no packages. Hand-written ones fill their fields with `Attributes` (see [entities](docs/entities.md#metadata-classes)). More examples, including sub-collections, transactions and batches, are in `firestore-mapper-examples`.

## Documentation

The [docs](docs/README.md) folder holds the guides. To move from jFirebase, see [docs/migrating-from-jfirebase.md](docs/migrating-from-jfirebase.md). To upgrade from 2.x, see [upgrading from 2.x](docs/known-behaviours.md#upgrading-from-2x), which also covers the data mover for prefixed children.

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
