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

The recipe moves you to 2.0.0, which behaves like jFirebase 1.6.x. Build and test there, then move to 3.x with [upgrading from 2.x](known-behaviours.md#upgrading-from-2x): 3.0 changes behaviour and needs code changes the recipe does not make.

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
- A package string you pass to `PersistenceServiceFactory.create` stays as it is. The 3.x factory takes no packages, so remove it by hand when you move to 3.x, and give hand-written metadata classes initializers (see [entities](entities.md#written-by-hand)).
- Import order. The import of the renamed `TypeResolver` annotation is added after your other imports. Reorder imports with your formatter if you care.

## Gradle

With Gradle the recipe rewrites the Java sources only (the packages and the annotation). It cannot change `build.gradle`: change the dependency there by hand to `io.github.bgizdov:firestore-mapper:2.0.0`. This path is not tested.

A minimal `build.gradle` to run the recipe with the OpenRewrite Gradle plugin:

```groovy
plugins {
    id("org.openrewrite.rewrite") version "<latest version>"
}

rewrite {
    activeRecipe("io.github.bgizdov.firestore.mapper.migration.MigrateFromJFirebase")
}

dependencies {
    rewrite("io.github.bgizdov:firestore-mapper-migration:2.0.0")
}
```

Then run `gradle rewriteRun` and review the changes with `git diff`.

## Firestore emulator

No gaps were found. Every integration test runs on the Firestore emulator.

## Not new, but worth knowing

The library rejects a bare `@Parent`. Older examples show `@Parent` together with `@IdReference(Person.class)` on the same field. The working form names the parent entity. Remove `@IdReference` from that field, and do not put both annotations on one field:

<!-- snippet: Pet.java#parent -->
```java
@Parent(Person.class)
private String personId;
```

You can also write `@Parent(collection = "...")`. This has been the case since 2021 and is not a change in 2.0.0.

For other behaviours that can surprise you, see [known behaviours](known-behaviours.md).
