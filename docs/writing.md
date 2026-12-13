# Writing data

`PersistenceService` has one method for each kind of write. This page covers them in turn. For each one it says what is written, what is returned and what happens to the create and update times. The samples use `Person` and `Employee` from [entities](entities.md), which also explains the metadata classes `Person_` and `Employee_` used by the attribute-based methods.

| Method | Writes | Returns | Create time | Update time |
| --- | --- | --- | --- | --- |
| `create(entity)` | a new document | the entity (a new one for a record) | set | set |
| `set(entities...)` | all fields, merged | `List<WriteResult>` | written only if the entity has one | set |
| `setOverwrite(entities...)` | all fields, replacing the document | `List<WriteResult>` | set if the entity has none | set |
| `set(entity, attribute)` | one field | `WriteResult` | not written | not written |
| `set(SetAttribute)` | the listed fields | `WriteResult` | not written | set (see the note on naming strategies below) |
| `update(UpdateAttribute)` | the listed fields | `WriteResult` | not written | set (see the note on naming strategies below) |
| `updateFields(path, ...)` | the named fields | `WriteResult` | not written | not written |
| `updateFields(keys, ...)` | the named fields | `WriteResult` | not written | not written |
| `remove(RemoveAttribute)` | deletes the listed fields | `WriteResult` | not written | not written |
| `delete(entities...)` | deletes documents | `List<WriteResult>` | - | - |

Errors reported by Firestore are wrapped in a `PersistenceException`. An entity with a missing id or parent id fails earlier, with a different exception. A missing parent id fails with a `NullPointerException` before anything is sent, whose message names the field ("parent id cannot be null: parentId"). `set(SetAttribute)`, `update(UpdateAttribute)`, `updateFields(keys, ...)` and `remove` wrap it in a `PersistenceException`, and so does `writeInBatch`. A missing id on `set` or `delete` leaves the Firestore SDK to report the error.

**Naming strategies.** The attribute-based methods (`set(entity, attribute)`, `set(SetAttribute)`, `update(UpdateAttribute)` and `remove`) write under the stored name the naming strategy gives the field, in batches and transactions too. The same holds for the update time they write. A `ValuePath` and `updateFields(path, field, value)` are used as given, so pass the stored names there. `updateFields(keys, ...)` takes Java property names and translates them. See [naming and prefix](naming-and-prefix.md#places-that-do-not-use-the-strategy).

## `create`

`create` writes a new document and returns the entity: the same instance for a class, a new one for a record.

<!-- snippet: WritingExamples.java#create -->
```java
final Person person = new Person();
person.setName("Ada");
person.setAge(30);
final Person created = service.create(person);
final String generatedId = created.getPersonId();
```

If the id is not set, Firestore generates one. It is stored in the `personId` field, like an id you set yourself, and it is set on the returned entity after the write succeeds.

Both times get the same value. If a document with that id exists, `create` throws a `PersistenceException` and the stored document is not changed.

A record entity cannot be changed, so for a record `create` returns a new record with the id and both times, and the record you passed stays as it was. Keep the returned one. See [records as entities](entities.md#records-as-entities).

## `set(T...)`

`set` writes every field of each entity into its document, merged with what is stored. It creates the document if it does not exist. All entities go in one batch, and you get one `WriteResult` per entity.

<!-- snippet: WritingExamples.java#set-merge -->
```java
final Person person = new Person();
person.setPersonId("p1");
person.setName("Grace");
final List<WriteResult> results = service.set(person); // age is written as null, the create time is left out
```

`set` saves the whole state of the entity, so a field that is `null` in the entity is written as `null`. Here the stored `age` becomes `null`, even if it was 30 before. To change some fields and leave the rest alone, use `set(entity, attribute)` or `set(SetAttribute)`.

`set` sets the update time, on the entity and in the document. A record is not changed: the update time goes only into the document. It never invents a create time: when the entity's `@CreateTime` field is `null`, the key is left out of the write, so the merge keeps the stored value. A document that `set` creates therefore has no create time. Use `create` for that, or give the entity a create time yourself. An entity you loaded carries its create time, and `set` writes it back unchanged. The same holds for `set` in batches and transactions, and for versioned entities.

## `setOverwrite`

`setOverwrite` is `set` without the merge. It replaces the document with the entity.

<!-- snippet: WritingExamples.java#set-overwrite -->
```java
final Person person = new Person();
person.setPersonId("p1");
person.setName("Grace");
final List<WriteResult> results = service.setOverwrite(person);
```

Unset fields are stored as `null`. The update time is always set. Because the document is replaced, a missing create time cannot be left to a merge, so `setOverwrite` sets it when the entity has none. Versioned entities are not supported: it throws an `UnsupportedOperationException`, use `set`.

## `set(T, Attribute)`

This form writes one field of the entity and nothing else. The other fields of the entity are ignored.

<!-- snippet: WritingExamples.java#set-field -->
```java
final Person person = new Person();
person.setPersonId("p1");
person.setAge(41);
final WriteResult result = service.set(person, Person_.age); // only age is written
```

Only `age` is written. The stored name stays as it is, and neither time changes.

Under a naming strategy this form writes the stored name of the attribute, for example `last_modified` for `lastModified` under `SNAKE_CASE`.

## `set(SetAttribute)`

`SetAttribute` names a document by its keys and lists the fields to write. The keys are the `@Id` field and, for a sub-collection entity, the `@Parent` field. You do not need an entity object.

<!-- snippet: WritingExamples.java#set-attribute -->
```java
final WriteResult result = service.set(
    SetAttribute.<Employee, String, String>withKeys(Employee_.employeeId, "e1")
        .withKey(Employee_.personId, "p1")
        .set(Employee_.salary, 120)
        .set(Employee_.phoneNumbers, "home", "1"));
```

`set(Employee_.phoneNumbers, "home", "1")` writes one key of a map field. The other keys of the map stay in place.

The update time is set. The create time is not touched. This is the way to change a few fields and bump the update time without writing the rest of the entity.

Under a naming strategy, `set(SetAttribute)` writes the stored names of the fields and of the update time, for example `display_name` and `last_modified` under `SNAKE_CASE`. `update(UpdateAttribute)` does the same. A `ValuePath` is written as given. See [naming and prefix](naming-and-prefix.md#places-that-do-not-use-the-strategy).

## `update(UpdateAttribute)`

`update` changes fields of an existing document. It is built like `SetAttribute`.

<!-- snippet: WritingExamples.java#update -->
```java
final WriteResult result = service.update(
    UpdateAttribute.<Person, String, String>withKeys(Person_.personId, "p1")
        .update(Person_.name, "Grace")
        .update(Person_.age, 51));
```

The listed fields change and the update time is set (under the stored name, see the naming-strategy note under `set(SetAttribute)`). The create time stays. If the document does not exist, `update` throws a `PersistenceException` and creates nothing. Use `set` when the document may be missing.

You can also update one entry of a map field, or a nested value by path:

<!-- snippet: WritingExamples.java#update-map -->
```java
final WriteResult result = service.update(
    UpdateAttribute.<Employee, String, String>withKeys(Employee_.employeeId, "e1")
        .withKey(Employee_.personId, "p1")
        .update(Employee_.phoneNumbers, "home", "1")
        .update(ValuePath.of(130, "salary")));
```

`ValuePath.of(value, "salary")` takes the value and then the path of field names to it.

With `update`, a map entry or a `ValuePath` writes the whole top-level field, so the other keys of that map are replaced. To change one key and keep the others, use `set(SetAttribute)` with a map key as shown above. It merges by field path.

## `updateFields`

`updateFields` changes named fields of one document, without loading or passing the entity. It comes in two forms: by key and by path.

### By key

`updateFields(keys, ...)` takes the keys of the document, the `@Id` and every `@Parent` and `@IdReference` value, as a list of `AttributeValue`s. It builds the path the same way `update(UpdateAttribute)` does, so the collection prefix applies and a prefixed child is found under its prefixed parent, at any depth.

<!-- snippet: WritingExamples.java#update-fields-keys -->
```java
final List<AttributeValue<Employee, ?>> keys = Arrays.asList(
    AttributeValue.of(Employee_.personId, "p1"),
    AttributeValue.of(Employee_.employeeId, "e1"));
final WriteResult result = service.updateFields(keys, "salary", 1600);
```

With a map, several fields are written in one call:

<!-- snippet: WritingExamples.java#update-fields-keys-map -->
```java
final List<AttributeValue<Employee, ?>> keys = Arrays.asList(
    AttributeValue.of(Employee_.personId, "p1"),
    AttributeValue.of(Employee_.employeeId, "e1"));
final Map<String, Object> fields = new HashMap<>();
fields.put("salary", 1700);
fields.put("joiningDate", new Date());
final WriteResult result = service.updateFields(keys, fields);
```

The field names are Java property names of the entity class. Each one is translated with the property naming strategy, so with a snake-case strategy `joiningDate` is written as `joining_date`, and the value is converted the way `set(entity)` converts it. Each name must be a stored property of the class. The `@Version` property, a `@Transient` property, a name that is not a property (a typo) and a dotted path such as `phoneNumbers.home` are rejected with an `IllegalArgumentException` that names the field, before anything is sent. To change one key of a map, put the whole map in the field. Missing keys fail the same way `update(UpdateAttribute)` does: an absent parent id, or an absent `@Id`, is a `PersistenceException`. A document that does not exist is a `PersistenceException` too, as with every `updateFields`. Neither the create time nor the update time is changed. In a transaction or a batch the same overload is `update(keys, field, value)`; see [transactions and batches](transactions-and-batches.md).

### By path

`updateFields(path, ...)` works on a document path, with no entity or metadata class. Use it for documents whose path you build yourself, or when you only have field names. The path is used as given. The collection prefix is not added, so with a prefix pass the prefixed path, for example `fu_person/p1/fu_employee/e1`.

<!-- snippet: WritingExamples.java#update-fields -->
```java
final WriteResult result = service.updateFields("person/p1", "age", 41);
```

`updateFields(path, field, value)` writes the field name as given. With a map, several fields are written in one call:

<!-- snippet: WritingExamples.java#update-fields-map -->
```java
final Map<String, Object> fields = new HashMap<>();
fields.put("name", "Grace");
fields.put("age", 51);
final WriteResult result = service.updateFields("person/p1", fields);
```

The map form translates each top-level key with the property naming strategy and serializes the values. With a snake-case strategy, `displayName` is written as `display_name`. The single-field form does not translate, so pass the stored name there.

Neither form changes the create time or the update time.

## `remove`

`remove` deletes fields from a document. The document stays.

<!-- snippet: WritingExamples.java#remove -->
```java
final WriteResult result = service.remove(
    RemoveAttribute.<Employee, String, String>withKeys(Employee_.employeeId, "e1")
        .withKey(Employee_.personId, "p1")
        .remove(Employee_.salary)
        .removeMapKey(Employee_.phoneNumbers, "home"));
```

`remove(Employee_.salary)` deletes the field `salary`: the key is gone, not set to `null`. `removeMapKey` deletes one key of a map field. The other keys stay. `removeMap` deletes the whole map field, and `removeByPath` deletes a nested path by field names.

`remove` does not change the update time. Under a naming strategy it removes the stored name of the field; see [naming and prefix](naming-and-prefix.md#places-that-do-not-use-the-strategy).

## `delete`

`delete` removes whole documents. It takes entities and uses their ids, and also the parent id for sub-collection entities. All deletes go in one batch, and you get one `WriteResult` per entity.

<!-- snippet: WritingExamples.java#delete -->
```java
final Person person = new Person();
person.setPersonId("p1");
final List<WriteResult> results = service.delete(person);
```

The document path comes from the entity, so set its id and, for a sub-collection entity, its parent id.

## `@Version`: optimistic locking

A field with `@Version` (type `Instant` or `Timestamp`) holds the update time of the document. It is filled on every read (`find`, `findById`, queries, pages and transaction reads) and never written to the document. An entity may also have an `@UpdateTime` field on another field; that one is written as before.

For an entity with a version:

- `create` works as usual and sets the version from the write result. For a record, the returned record carries it.
- `set(entity...)` and `set(entity, attribute)` become an update of the full map that fails if the document changed since it was read. Null fields are written as explicit nulls, except a null create time, which is left out as in a plain `set`. An update replaces each top-level field, so a nested map is replaced, not merged as in a plain `set`. The version of a class is refreshed after the write. A record cannot be refreshed: it keeps the version it was read with, so read it again before its next write, or that write throws an `OptimisticLockException`.
- `set(entity, attribute)` on an attribute that is not stored (for example the version itself) throws an `IllegalArgumentException`.
- `delete` fails if the document changed or is gone. It does not refresh the version.
- `setOverwrite` throws an `UnsupportedOperationException`.
- A `null` version on `set` or `delete` throws an `IllegalStateException`: "`<Class> <path>` has no version: read it first, or use create".
- If the document changed or was deleted since the read, an `OptimisticLockException` is thrown: "Document(s) `<paths>` changed or deleted since read".

The attribute-only writes (`set(SetAttribute)`, `update(UpdateAttribute)`, `remove` and both `updateFields` forms) carry no entity and stay unconditional.

<!-- snippet: WritingExamples.java#version -->
```java
final Account account = service.findById(collection(Account.class).withId("a1")).orElseThrow();
account.setBalance(account.getBalance() + 10);
try {
    service.set(account);
} catch (final OptimisticLockException e) {
    // somebody else wrote the document: read it again and retry
}
```

See [transactions and batches](transactions-and-batches.md#version-in-batches-and-transactions) for the rules there.
