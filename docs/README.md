# firestore-mapper documentation

- [getting-started.md](getting-started.md): the dependency, the supported SDK range, creating the service and saving a first entity.
- [entities.md](entities.md): `@Entity`, `@Id`, create and update times, `@Temporal`, `@Transient` and hand-written metadata classes.
- [writing.md](writing.md): `create`, `set`, `setOverwrite`, `update`, `updateFields`, `remove` and `delete`.
- [querying.md](querying.md): `find`, `findById`, `findSnapshotById`, filters, ordering, cursors, `select`, `count` and `sum`.
- [transactions-and-batches.md](transactions-and-batches.md): `runTransaction` and `writeInBatch`.
- [sub-collections.md](sub-collections.md): `@Parent`, `@IdReference` and collection-group queries.
- [naming-and-prefix.md](naming-and-prefix.md): property naming strategies and the collection name prefix.
- [types-and-polymorphism.md](types-and-polymorphism.md): `LocalDate`, `LocalDateTime`, `BigDecimal`, `@JsonSubTypes` and `@TypeResolver`.
- [known-behaviours.md](known-behaviours.md): behaviours of 2.1.1 that can surprise you, with workarounds.
- [migrating-from-jfirebase.md](migrating-from-jfirebase.md): moving an application from jFirebase to firestore-mapper 2.0.0.

Every Java sample in these pages is a copy of a tagged region in `firestore-mapper-examples`, which is compiled and checked by `DocsSnippetsTest`.
