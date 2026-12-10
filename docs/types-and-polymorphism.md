# Field types and polymorphism

## Supported field types

An entity field, or a field of a nested object, can have one of these types.

| Type | Notes |
| --- | --- |
| `String`, `boolean`/`Boolean` | stored as is |
| `int`/`Integer`, `long`/`Long`, `float`/`Float`, `double`/`Double` | stored as is; a number read from Firestore is converted to the field type |
| `Number` | read back as the stored `Long` or `Double`; a non-number value is rejected |
| `BigDecimal` | see [BigDecimal](#bigdecimal) |
| `Date`, `Timestamp` | stored as Firestore timestamps |
| `LocalDate`, `LocalDateTime` | see [LocalDate and LocalDateTime](#localdate-and-localdatetime) |
| `GeoPoint`, `Blob` | Firestore types, stored as is |
| enums | stored by name, or by the `@PropertyName` value of the constant |
| `List<T>` | `T` is any supported type |
| `Map<String, T>` | the keys must be strings |
| a class with getters and setters or public fields | stored as a nested map; reading it needs a no-argument constructor |

Not supported: `short`, `char`, arrays, `Set` and other collections that are not a `List`, and maps with keys that are not strings. Using one of these throws an exception, on save and on read.

A `List<? extends Number>` field is read the same way, element by element: each element comes back as the stored `Long` or `Double`. If you need a specific type, declare the element type, for example `List<Long>`.

When a stored number is read into a `double` field, a `long` that a double cannot hold exactly is rejected, `Long.MAX_VALUE` included. Read it into a `long` field instead.

The sample entity below uses several of them.

<!-- snippet: Invoice.java#invoice -->
```java
@Data
@Entity("invoice")
public class Invoice {

    @Id
    private String invoiceId;

    private BigDecimal total;
    private LocalDate dueDate;
    private LocalDateTime paidAt;
    private List<String> tags;
    private Map<String, Integer> quantities;
}
```

## LocalDate and LocalDateTime

A `LocalDate` or `LocalDateTime` field is stored as a `Date`, at UTC. A `LocalDate` is stored as midnight UTC of that day. When a value is read, the stored time is converted back at UTC. No time zone of the JVM is involved. The field may carry `@Temporal` with `TemporalType.LOCAL_DATE` or `TemporalType.LOCAL_DATE_TIME`, as in [entities](entities.md); the stored value is the same.

<!-- snippet: TypeExamples.java#save-invoice -->
```java
final Invoice invoice = new Invoice();
invoice.setTotal(new BigDecimal("12.5"));
invoice.setDueDate(LocalDate.of(2026, 12, 31));
invoice.setPaidAt(LocalDateTime.of(2026, 12, 1, 9, 30));
final Invoice created = service.create(invoice);
```

Here `dueDate` is stored as 2026-12-31 00:00 UTC and `paidAt` as 2026-12-01 09:30 UTC. A stored `Date` or `Timestamp` can be read into either type.

## BigDecimal

A `BigDecimal` is written as a Firestore double. That is only allowed when the double is exact: the double of the value must give back the same number. `12.5` and `0.1` pass. A value such as `0.10000000000000000001` does not, and saving it throws an `EntityDeclarationException` that names the value. Nothing is written.

<!-- snippet: TypeExamples.java#inexact -->
```java
final Invoice invoice = new Invoice();
invoice.setTotal(new BigDecimal("0.10000000000000000001"));
return service.create(invoice); // throws EntityDeclarationException
```

A `null` is written as `null`. When a `BigDecimal` field is read, an integer, a double or a string in the document is converted to it. The scale can change on the way: `40` is stored as `40.0` and read back as `40.0`. Compare with `compareTo`, not `equals`.

## Subclasses chosen by a field: `@JsonSubTypes`

To read a document as one of several subclasses, put `@JsonTypeInfo` and `@JsonSubTypes` from Jackson on the base class. The `property` names a stored field. Its value picks the subclass.

<!-- snippet: Notice.java#notice -->
```java
@Data
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
    @JsonSubTypes.Type(value = EmailNotice.class, name = "email"),
    @JsonSubTypes.Type(value = SmsNotice.class, name = "sms")
})
public class Notice {

    private String type;
    private String text;
}
```

A document with `type` equal to `email` is read as an `EmailNotice`, and `sms` as an `SmsNotice`. Any other value, or a missing `type`, gives a plain `Notice`. Only the `property` form is read. The library does not write Jackson type information. It stores the bean's own properties only, so `type` holds whatever the field holds. Set it yourself: an `EmailNotice` saved without `setType("email")` is stored with `type` null, and reads back as a plain `Notice`. `@JsonTypeInfo` without `@JsonSubTypes` has no effect.

A subclass that you save as its own entity needs its own `@Entity`. See [entities](entities.md).

## Subclasses chosen by code: `@TypeResolver`

When one field is not enough, put `@TypeResolver` on the base class and write a `DocumentTypeResolver`.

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

The resolver gets the whole document as a map. The keys are the field names as stored in Firestore, so under a naming strategy you read `display_name`, not `displayName`. It returns the class to create, or `null` for the declared class.

- The annotation takes precedence over `@JsonSubTypes` on the same class.
- The resolver also runs for nested objects and for the elements of a list.
- Each resolver class has one instance, shared by all reads. It needs a no-argument constructor and must be thread safe.
- The returned class must be the class being read or a subclass of it. If it is an unrelated class, reading throws an exception that names both classes. The exception does not apply when you read a subclass directly (see below).
- An exception thrown in `resolve` is wrapped in one that names the resolver and the class.
- The map holds missing and non-string values as they are. Check for them.

`@TypeResolver` is inherited, but reading a subclass directly keeps that subclass. `Circle` is read as a `Circle` even when the resolver returns an unrelated class or `null`, while `Shape` is read as `Circle` or `Shape` as the resolver decides. `@Entity` is the opposite: it is not inherited, and a subclass that you save must declare its own. See [entities](entities.md).
