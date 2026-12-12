# Getting started

This page takes you from an empty project to one saved, loaded and queried document.

## Requirements

- Java 17 or newer.
- `google-cloud-firestore` from the `libraries-bom`, version 26.37.0 to 26.94.0.

## Add the dependency

```xml
<dependency>
    <groupId>io.github.bgizdov</groupId>
    <artifactId>firestore-mapper</artifactId>
    <version>2.3.0</version>
</dependency>
```

firestore-mapper declares `google-cloud-firestore` as `provided`. It does not bring the SDK with it, so your application must declare the SDK itself. The simplest way is to import the BOM and add the SDK without a version:

```xml
<dependencyManagement>
    <dependencies>
        <dependency>
            <groupId>com.google.cloud</groupId>
            <artifactId>libraries-bom</artifactId>
            <version>26.94.0</version>
            <type>pom</type>
            <scope>import</scope>
        </dependency>
    </dependencies>
</dependencyManagement>

<dependencies>
    <dependency>
        <groupId>com.google.cloud</groupId>
        <artifactId>google-cloud-firestore</artifactId>
    </dependency>
</dependencies>
```

## Add the annotation processor

`firestore-mapper-processor` generates a metadata class for each entity when you compile. It is needed at compile time only. Use the same version as the library, because generated code calls library methods added in 2.3.0.

With Maven, add it to the compiler's processor path. Setting `annotationProcessorPaths` turns off processor discovery on the class path, so list every processor you use, Lombok included:

```xml
<plugin>
    <groupId>org.apache.maven.plugins</groupId>
    <artifactId>maven-compiler-plugin</artifactId>
    <configuration>
        <annotationProcessorPaths>
            <path>
                <groupId>org.projectlombok</groupId>
                <artifactId>lombok</artifactId>
                <version>1.18.48</version>
            </path>
            <path>
                <groupId>io.github.bgizdov</groupId>
                <artifactId>firestore-mapper-processor</artifactId>
                <version>2.3.0</version>
            </path>
        </annotationProcessorPaths>
    </configuration>
</plugin>
```

With Gradle:

```groovy
dependencies {
    implementation 'io.github.bgizdov:firestore-mapper:2.3.0'
    annotationProcessor 'io.github.bgizdov:firestore-mapper-processor:2.3.0'
}
```

The processor is an aggregating incremental processor for Gradle. It reads fields, not getters, so it works next to Lombok in any order.

## Write an entity

An entity is a plain class with `@Entity` and an `@Id` field. The sample uses Lombok `@Data` for the getters and setters. The library does not need Lombok.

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

When you compile, the processor writes `Book_` in the same package. It holds one attribute per field, such as `public static volatile Attribute<Book, Integer> publishedYear`, and a `MapAttribute` for `notes`. You pass these attributes to queries and updates. The processor also reports entity mistakes, such as a missing `@Id`, as compile errors. [Entities](entities.md#metadata-classes) explains the metadata classes and the checks.

## Create the service

Build a `PersistenceService` from a `Firestore` instance:

<!-- snippet: GettingStartedExamples.java#create-service -->
```java
final Firestore firestore = FirestoreOptions.getDefaultInstance().getService();
final PersistenceService service = PersistenceServiceFactory.create(firestore);
```

`FirestoreOptions.getDefaultInstance()` uses Application Default Credentials and takes the project from the environment. To use another project or other credentials, build the options yourself.

Generated metadata classes fill their attributes themselves when they are first used, so the factory needs no packages. If you also have metadata classes written by hand, give the factory the packages that hold them:

<!-- snippet: GettingStartedExamples.java#create-service-packages -->
```java
final PersistenceService service = PersistenceServiceFactory.create(firestore, "io.github.bgizdov.firestore.mapper.examples.entity");
```

The factory scans those packages for classes annotated with `@Metadata` and fills their `Attribute` fields. Do this once, when the application starts, before you use any hand-written metadata class. The `@EnableMetadata` annotation is not read by the library, so you do not need it.

## Save and load a document

`create` stores the entity and returns it. If the id field is `null`, the library generates an id and sets it on the returned entity. `findById` returns an `Optional`.

<!-- snippet: GettingStartedExamples.java#create-and-find -->
```java
final Book book = new Book();
book.setTitle("Dune");
book.setPublishedYear(1965);
final Book created = service.create(book);

final Optional<Book> found = service.findById(
        QueryBuilder.collection(Book.class).withId(created.getBookId()));
```

`create` also fills `@CreateTime` and `@UpdateTime` fields, if the entity has them. If a document with the same id already exists, `create` throws a `PersistenceException`.

Query and update by attribute:

<!-- snippet: GettingStartedExamples.java#query-and-update -->
```java
final List<Book> dune = service.find(QueryBuilder.collection(Book.class).whereEqualTo(Book_.title, "Dune"));

service.update(UpdateAttribute.<Book, String, String>withKeys(Book_.bookId, dune.get(0).getBookId())
        .update(Book_.publishedYear, 1966));
```

## Run against the emulator

Point the `Firestore` client at the emulator and use no credentials. The rest of the code does not change:

<!-- snippet: GettingStartedExamples.java#emulator -->
```java
final Firestore firestore = FirestoreOptions.newBuilder()
        .setProjectId("demo-project")
        .setHost(emulatorHost) // for example "localhost:8080"
        .setCredentials(NoCredentials.getInstance())
        .build()
        .getService();
final PersistenceService service = PersistenceServiceFactory.create(firestore);
```

The library's own integration tests run this way, against the Firestore emulator in a container.

## Next

- [Entities](entities.md)
- [Writing](writing.md)
- [Querying](querying.md)
