# Migrating from jFirebase

firestore-mapper 2.0.0 is the renamed continuation of jFirebase 1.6.x. Only names changed. Behaviour is the same, and the data stored in Firestore is unaffected, because the library never stores class names in documents.

Requires Java 17 or newer.

## Run the recipe

From your project root:

```bash
mvn -U org.openrewrite.maven:rewrite-maven-plugin:run \
  -Drewrite.recipeArtifactCoordinates=io.github.bgizdov:firestore-mapper-migration:2.0.0 \
  -Drewrite.activeRecipes=io.github.bgizdov.firestore.mapper.migration.MigrateFromJFirebase
```

Review the changes with `git diff`, then build.

## What changes

| Old | New |
|---|---|
| Maven `com.github.bgizdov:jFirebase` (JitPack), `in.kuros:jFirebase`, `com.github.kuros:jFirebase` | `io.github.bgizdov:firestore-mapper:2.0.0` |
| package `in.kuros.jfirebase.provider.firebase` (and `.query`) | `io.github.bgizdov.firestore.mapper.provider.firestore` (and `.query`) |
| package `in.kuros.jfirebase` (all other sub-packages) | `io.github.bgizdov.firestore.mapper` |
| annotation `in.kuros.jfirebase.entity.JFirebaseTypeResolver` | `io.github.bgizdov.firestore.mapper.entity.TypeResolver` |

No other type, method or field was renamed.

How the recipe treats the dependency version:

- A literal version, or a range such as `[0.0, 2.0)`, becomes `2.0.0`.
- A version held in a property keeps the property, and the property's value becomes `2.0.0`.
- A `dependencyManagement` entry is moved to the new coordinates at `2.0.0`.

## What is not changed for you

- The `jitpack.io` repository entry stays. Remove it by hand if nothing else needs it.
- The package string you pass to `PersistenceServiceFactory.create` names your own entity package. It stays as it is.

## Gradle

Run the same recipe through the OpenRewrite Gradle plugin, with `io.github.bgizdov:firestore-mapper-migration:2.0.0` as the recipe dependency and `io.github.bgizdov.firestore.mapper.migration.MigrateFromJFirebase` as the active recipe. This has not been tested. Otherwise, change the dependency and the imports by hand using the table above.

## Firestore emulator

No gaps were found. Every integration test runs on the Firestore emulator.

## Not new, but worth knowing

The library rejects a bare `@Parent`. Older examples show `@Parent` together with `@IdReference(Person.class)` on the same field. The working form names the parent entity:

```java
@Parent(Person.class)
private String personId;
```

You can also write `@Parent(collection = "...")`. This has been the case since 2021 and is not a change in 2.0.0.
