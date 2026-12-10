# Getting started

This page takes you from an empty project to one saved and one loaded document.

## Requirements

- Java 17 or newer.
- `google-cloud-firestore` from the `libraries-bom`, version 26.37.0 to 26.94.0.

## Add the dependency

```xml
<dependency>
    <groupId>io.github.bgizdov</groupId>
    <artifactId>firestore-mapper</artifactId>
    <version>2.1.1</version>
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

## Write an entity and, if you need it, a metadata class

An entity is a plain class with `@Entity` and an `@Id` field. The sample uses Lombok `@Data` for the getters and setters. The library does not need Lombok.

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

`create` and `findById` need only the entity. To name fields in queries and updates, write a metadata class by hand. It holds an `Attribute` for each field you want to name, and you pass those attributes to queries and updates:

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

[Entities](entities.md) explains both classes in detail.

## Create the service

Build a `PersistenceService` from a `Firestore` instance. Give the factory the packages that hold your metadata classes:

<!-- snippet: GettingStartedExamples.java#create-service -->
```java
final Firestore firestore = FirestoreOptions.getDefaultInstance().getService();
final PersistenceService service = PersistenceServiceFactory.create(firestore, "io.github.bgizdov.firestore.mapper.examples.entity");
```

`FirestoreOptions.getDefaultInstance()` uses Application Default Credentials and takes the project from the environment. To use another project or other credentials, build the options yourself.

The factory scans those packages for classes annotated with `@Metadata` and fills their `Attribute` fields. Do this once, when the application starts, before you use any metadata class. The `@EnableMetadata` annotation is not read by the library, so you do not need it.

## Save and load a document

`create` stores the entity and returns it. If the id field is `null`, the library generates an id and sets it on the returned entity. `findById` returns an `Optional`.

<!-- snippet: GettingStartedExamples.java#create-and-find -->
```java
final Person person = new Person();
person.setName("Ada");
person.setAge(36);
final Person created = service.create(person);

final Optional<Person> found = service.findById(
        QueryBuilder.collection(Person.class).withId(created.getPersonId()));
```

`create` also fills the `@CreateTime` and `@UpdateTime` fields. If a document with the same id already exists, `create` throws a `PersistenceException`.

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
final PersistenceService service = PersistenceServiceFactory.create(firestore, "io.github.bgizdov.firestore.mapper.examples.entity");
```

The library's own integration tests run this way, against the Firestore emulator in a container.

## Next

- [Entities](entities.md)
- [Writing](writing.md)
- [Querying](querying.md)
