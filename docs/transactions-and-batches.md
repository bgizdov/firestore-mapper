# Transactions and batches

`runTransaction` and `writeInBatch` run several writes as one unit. Both hand your function an object with similar write methods. A transaction can also read. What each write method does is described in [writing](writing.md); this page covers what is different inside a transaction or a batch. `set(entity)` merges, as in the service, and `setOverwrite(entity)` replaces the document (see [`set` and `setOverwrite`](#set-and-setoverwrite)).

The samples use `Person` and `Employee` from [entities](entities.md).

## Transactions

`runTransaction` takes a function and returns what the function returns.

<!-- snippet: TransactionExamples.java#transaction-read-write -->
```java
final List<Employee> raised = service.runTransaction(tx -> {
    final List<Employee> employees =
        tx.get(collection(Person.class).withId("p1").subCollection(Employee.class));
    employees.forEach(employee -> {
        employee.setSalary(employee.getSalary() + 100);
        tx.set(employee);
    });
    return employees;
});
```

The `Transaction` has the write methods of `WriteBatch` and two read methods:

| Method | Does |
| --- | --- |
| `get(query)` | returns the entities that match the query, as a `List` |
| `findById(query)` | returns an `Optional` with the entity, empty if there is none |

<!-- snippet: TransactionExamples.java#transaction-find-by-id -->
```java
final Optional<Employee> employee = service.runTransaction(tx ->
    tx.findById(collection(Person.class).withId("p1")
        .subCollection(Employee.class).withId("e1")));
```

The write methods are listed below under [batches](#batches). This sample calls `create`, `update(UpdateAttribute)`, `update(path, field, value)`, `update(keys, field, value)`, `remove` and `delete`. The path form uses the path as given; the key form builds it from the keys of the document and applies the collection prefix, as in [writing](writing.md#updatefields).

<!-- snippet: TransactionExamples.java#transaction-writes -->
```java
service.runTransaction(tx -> {
    final Person person = new Person();
    person.setPersonId("p2");
    person.setName("Bob");
    tx.create(person);

    tx.update(UpdateAttribute.<Person, String, String>withKeys(Person_.personId, "p1")
        .update(Person_.age, 51));
    tx.update("person/p1", "name", "Grace");
    tx.update(Arrays.asList(AttributeValue.of(Employee_.personId, "p1"),
        AttributeValue.of(Employee_.employeeId, "e1")), "salary", 1600);
    tx.remove(RemoveAttribute.<Person, String, String>withKeys(Person_.personId, "p3")
        .remove(Person_.age));

    final Person gone = new Person();
    gone.setPersonId("p4");
    tx.delete(gone);
    return null;
});
```

`set(SetAttribute)` is used the same way as in the batch sample further down.

### When the function throws

If your function throws, nothing is written. The caller gets a `PersistenceException`. Its cause is an `ExecutionException`, and the root cause is the exception you threw.

<!-- snippet: TransactionExamples.java#transaction-rollback -->
```java
try {
    return service.runTransaction(tx -> {
        final Person person = new Person();
        person.setPersonId("p5");
        tx.set(person);
        throw new IllegalStateException("stop");
    });
} catch (final PersistenceException e) {
    // e.getCause() is an ExecutionException whose cause is the IllegalStateException
    return null;
}
```

## Batches

`writeInBatch` takes a consumer of a `WriteBatch`. The writes are collected and sent in one commit. The result is one `WriteResult` per write.

<!-- snippet: TransactionExamples.java#batch -->
```java
final List<WriteResult> results = service.writeInBatch(batch -> {
    final Person ada = new Person();
    ada.setPersonId("p1");
    ada.setName("Ada");
    batch.set(ada);

    final Person bob = new Person();
    bob.setPersonId("p2");
    bob.setName("Bob");
    batch.create(bob);

    final Person old = new Person();
    old.setPersonId("p3");
    batch.delete(old);

    batch.update("person/p1", "age", 1);
    batch.update(Arrays.asList(AttributeValue.of(Employee_.personId, "p1"),
        AttributeValue.of(Employee_.employeeId, "e1")), "salary", 1600);
});
```

The attribute-based writes need the metadata classes from [entities](entities.md).

<!-- snippet: TransactionExamples.java#batch-attributes -->
```java
final List<WriteResult> results = service.writeInBatch(batch -> {
    batch.set(SetAttribute.<Employee, String, String>withKeys(Employee_.employeeId, "e1")
        .withKey(Employee_.personId, "p1")
        .set(Employee_.salary, 120));
    batch.update(UpdateAttribute.<Person, String, String>withKeys(Person_.personId, "p1")
        .update(Person_.name, "Grace"));
    batch.remove(RemoveAttribute.<Person, String, String>withKeys(Person_.personId, "p1")
        .remove(Person_.age));
});
```

If the consumer throws, no commit happens. The exception reaches the caller wrapped in a `PersistenceException`.

## Create and update times

These rules hold for `WriteBatch` methods, in a batch and in a transaction.

| Method | Create time | Update time |
| --- | --- | --- |
| `create(entity)` | set | set, to the same value |
| `set(entity)` | written only if the entity has one | set |
| `setOverwrite(entity)` | set if the entity has none | set |
| `set(SetAttribute)` | not touched | set (under the stored name) |
| `update(UpdateAttribute)` | not touched | set (under the stored name) |
| `remove(RemoveAttribute)` | not touched | not touched |
| `update(path, field, value)` | not touched | not touched |
| `update(keys, field, value)` | not touched | not touched |
| `delete(entity)` | - | - |

These are the rules of the service too (see [writing](writing.md)). `set` never invents a create time: when the entity has none, the key is left out of the write and the merge keeps the stored value. `create` gives both times one value.

A generated id is stored in the `@Id` field, as in the service. `create` returns the entity with the id already set, because you need it inside the function; if the commit then fails, a class keeps an id that was never stored. For a record, it returns a new record with the id and both times. The version of a document only exists after the commit, so a versioned record created in a batch or a transaction has no version: read it before a versioned write.

A field is only a create or update time if it has `@CreateTime` or `@UpdateTime`; see [entities](entities.md).

## `set` and `setOverwrite`

`set(entity)` merges the entity into the stored document, like `PersistenceService.set`. Fields that the class does not map stay in the stored document, and a `null` field is written as `null`.

`setOverwrite(entity)` writes the whole entity with no merge, like `setOverwrite` in [writing](writing.md#setoverwrite). Fields that the class does not map are removed from the stored document.

<!-- snippet: TransactionExamples.java#batch-set-overwrite -->
```java
service.writeInBatch(batch -> {
    final Person grace = new Person();
    grace.setPersonId("p1");
    grace.setName("Grace");
    batch.set(grace);          // merged into the stored document
    final Person ada = new Person();
    ada.setPersonId("p2");
    ada.setName("Ada");
    batch.setOverwrite(ada);   // replaces the stored document
});
```

Versioned entities do not support `setOverwrite`: it throws an `UnsupportedOperationException` from your function (not wrapped).

## Naming strategies

The attribute-based writes (`set(SetAttribute)`, `update(UpdateAttribute)` and `remove(RemoveAttribute)`) use the stored name the naming strategy gives the field, here as in the service. A batch or transaction uses the naming strategy and collection prefix of the service that opened it. See [naming and prefix](naming-and-prefix.md#places-that-do-not-use-the-strategy).

## `@Version` in batches and transactions

Versioned entities (see [writing](writing.md#version-optimistic-locking)) follow the same rules in `writeInBatch` and `runTransaction`: `set` is an update of the full map with a precondition on the version, `delete` has the same precondition, `setOverwrite` is not available, and a `null` version throws an `IllegalStateException` straight from your function (not wrapped).

- **Batches** refresh the version of each written class after the commit. A record is not changed, so read it again.
- **Transactions** do not refresh it: the SDK gives no per-write result. Read the entity again.
- A transaction is not retried when a versioned write conflicts. The `OptimisticLockException` reaches the caller.
- If a commit mixes versioned writes with a plain write whose own precondition fails (for example an `update` of a missing document), the failure is reported as an `OptimisticLockException` that names the versioned paths.
