# Writing data

`PersistenceService` has one method for each kind of write. This page covers them in turn. For each one it says what is written, what is returned and what happens to the create and update times. The samples use `Person` and `Employee` from [entities](entities.md), which also explains the metadata classes `Person_` and `Employee_` used by the attribute-based methods.

| Method | Writes | Returns | Create time | Update time |
| --- | --- | --- | --- | --- |
| `create(entity)` | a new document | the entity | set | set |
| `set(entities...)` | all fields, merged | `List<WriteResult>` | set if the entity has none | set |
| `setOverwrite(entities...)` | all fields, replacing the document | `List<WriteResult>` | set if the entity has none | set |
| `set(entity, attribute)` | one field | `WriteResult` | not written | not written |
| `set(SetAttribute)` | the listed fields | `WriteResult` | not written | set (not refreshed under a naming strategy) |
| `update(UpdateAttribute)` | the listed fields | `WriteResult` | not written | set (not refreshed under a naming strategy) |
| `updateFields(path, ...)` | the named fields | `WriteResult` | not written | not written |
| `remove(RemoveAttribute)` | deletes the listed fields | `WriteResult` | not written | not written |
| `delete(entities...)` | deletes documents | `List<WriteResult>` | - | - |

Errors reported by Firestore are wrapped in a `PersistenceException`. An entity with a missing id or parent id fails earlier, with a different exception: a missing parent id throws `EntityDeclarationException`, and a missing id on `set` or `delete` leaves the Firestore SDK to report the error.

## `create`

`create` writes a new document and returns the same entity.

<!-- snippet: WritingExamples.java#create -->
```java
final Person person = new Person();
person.setName("Ada");
person.setAge(30);
final Person created = service.create(person);
final String generatedId = created.getPersonId();
```

If the id is not set, Firestore generates one. It is set on the returned entity. The stored `personId` field stays `null`; the id is only in the document path.

Both times get the same value. If a document with that id exists, `create` throws a `PersistenceException` and the stored document is not changed.

## `set(T...)`

`set` writes every field of each entity into its document, merged with what is stored. It creates the document if it does not exist. All entities go in one batch, and you get one `WriteResult` per entity.

<!-- snippet: WritingExamples.java#set-merge -->
```java
final Person person = new Person();
person.setPersonId("p1");
person.setName("Grace");
final List<WriteResult> results = service.set(person); // age is written as null
```

A field that is `null` in the entity is written as `null`. Here the stored `age` becomes `null`, even if it was 30 before.

`set` sets the update time. It sets the create time too when the entity has no create time. Because a fresh entity has none, `set` normally replaces the stored create time with the new time. To keep the stored create time, load the entity first and pass that one in.

## `setOverwrite`

`setOverwrite` is `set` without the merge. It replaces the document with the entity.

<!-- snippet: WritingExamples.java#set-overwrite -->
```java
final Person person = new Person();
person.setPersonId("p1");
person.setName("Grace");
final List<WriteResult> results = service.setOverwrite(person);
```

Unset fields are stored as `null`. The times behave as in `set`: the update time is always set, and the create time is set when the entity has none.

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

Under a naming strategy, `set(SetAttribute)` does not refresh the mapped update-time field. It writes the time under the Java field name, which adds a second key, while the translated key (for example `last_modified`) keeps its old value. `update` behaves the same way. See [known behaviours](known-behaviours.md) and [naming and prefix](naming-and-prefix.md).

## `update(UpdateAttribute)`

`update` changes fields of an existing document. It is built like `SetAttribute`.

<!-- snippet: WritingExamples.java#update -->
```java
final WriteResult result = service.update(
    UpdateAttribute.<Person, String, String>withKeys(Person_.personId, "p1")
        .update(Person_.name, "Grace")
        .update(Person_.age, 51));
```

The listed fields change and the update time is set (see the naming-strategy note under `set(SetAttribute)`). The create time stays. If the document does not exist, `update` throws a `PersistenceException` and creates nothing. Use `set` when the document may be missing.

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

`updateFields` works on a document path, with no entity or metadata class. Use it for sub-collection documents whose path you build yourself, or when you only have field names.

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

`remove` does not change the update time.

## `delete`

`delete` removes whole documents. It takes entities and uses their ids, and also the parent id for sub-collection entities. All deletes go in one batch, and you get one `WriteResult` per entity.

<!-- snippet: WritingExamples.java#delete -->
```java
final Person person = new Person();
person.setPersonId("p1");
final List<WriteResult> results = service.delete(person);
```

The document path comes from the entity, so set its id and, for a sub-collection entity, its parent id.
