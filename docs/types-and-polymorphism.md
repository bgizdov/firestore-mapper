# Field types and polymorphism

## Supported field types

An entity field, or a field of a nested object, can have one of these types.

| Type | Notes |
| --- | --- |
| `String`, `boolean`/`Boolean` | stored as is |
| `int`/`Integer`, `long`/`Long`, `float`/`Float`, `double`/`Double` | stored as is; a number read from Firestore is converted to the field type |
| `Number` | read back as the stored `Long` or `Double`; a non-number value is rejected |
| `BigDecimal` | see [BigDecimal](#bigdecimal) |
| `Instant` | see [Instant](#instant) |
| `Date`, `Timestamp` | stored as Firestore timestamps |
| `LocalDate`, `LocalDateTime` | see [LocalDate and LocalDateTime](#localdate-and-localdatetime) |
| `GeoPoint`, `Blob` | Firestore types, stored as is |
| enums | stored by name, or by the `@PropertyName` value of the constant |
| `List<T>` | `T` is any supported type |
| `Map<String, T>` | the keys must be strings |
| a class with getters and setters or public fields | stored as a nested map; reading it needs a no-argument constructor |
| a `record` | a nested value, see [Records](#records); a record can also be an entity |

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

## Instant

Since 2.2.0 an `Instant` is written as a Firestore `Timestamp` and read back as an `Instant`. It works as a field, a list element and a map value. Firestore keeps microseconds, so anything finer is dropped on write.

Before 2.2.0 an `Instant` field was written as a map `{epochSecond, nano}`. Data stored in that shape is not read as an `Instant` since 2.2.0. See [upgrading from 2.1.1](known-behaviours.md#upgrading-from-211-to-22).

## Records

A `record` can be a nested value of an entity: a field, a `List<R>` element or a `Map<String, R>` value. It is written from its accessors and read through its canonical constructor. The naming strategy applies to the component names, like for a bean.

A record can also be an `@Entity` itself. Then every entity annotation works on its components, `@Transient` and `@Temporal` included; see [entities](entities.md#records-as-entities). The rules below are for a nested record value. An entity record is read through the same mapper, so a missing component reading as `null` or `0`, the error that names the component, and the rejection of type-variable components also hold for it; `@Convert` applies, `@Transient` and `@Temporal` are honoured on an entity record, and `@TypeResolver` is not applied:

- A component missing from the stored map reads as `null`, or as `0` or `false` for a primitive component.
- `@Convert` on a component applies. `@Transient`, `@Exclude` and `@Temporal` on a component are ignored.
- `@TypeResolver` is not applied inside records, and a component cannot have an interface or type-variable type.
- A read failure, including an exception from the constructor, names the record and the component.

A record is also the result type of a [projection](querying.md#projections).

## `@Convert`: your own converter

`@Convert` on a field stores it through a `Converter<J, S>`, where `J` is the Java type and `S` a type Firestore stores natively (`String`, `Long`, `Double`, `Boolean`, `Timestamp`, `Blob`, `GeoPoint`, `DocumentReference`, `Map<String, Object>`, `List<Object>`).

<!-- snippet: MoneyConverter.java#converter -->
```java
public class MoneyConverter implements Converter<Money, String> {
    public String toStored(final Money value) {
        return value.toString();
    }

    public Money fromStored(final String stored) {
        return Money.parse(stored);
    }
}
```

Put it on the field with `@Convert`:

<!-- snippet: Product.java#product -->
```java
@Data
@Entity("product")
public class Product {

    @Id
    private String productId;

    @Convert(MoneyConverter.class)
    private Money price;
}
```

- `J` must match the field type exactly. On a `List<J>` or a `Map<String, J>` field it matches the element or value type, and the converter runs per element or value.
- `null` bypasses the converter in both directions, so `toStored` and `fromStored` never see it.
- A converter needs a public no-argument constructor. There is one shared instance per class, so it must be stateless and thread safe.
- `@Convert` cannot be combined with `@Temporal` or `@Version`. A wrong declaration throws an `EntityDeclarationException` naming the class and the field when the class is first mapped.
- It applies to entity writes, attribute writes and reads. For filters, only the `Attribute` forms of `where*` convert the value (see [querying](querying.md#conditions)). Aggregations reject an attribute with `@Convert`.

## BigDecimal

A `BigDecimal` is written as a Firestore double. That is only allowed when the double is exact: the double of the value must give back the same number. `12.5` and `0.1` pass. A value such as `0.10000000000000000001` does not, and saving it throws an `EntityDeclarationException` that names the value. Nothing is written.

<!-- snippet: TypeExamples.java#inexact -->
```java
final Invoice invoice = new Invoice();
invoice.setTotal(new BigDecimal("0.10000000000000000001"));
return service.create(invoice); // throws EntityDeclarationException
```

`BigDecimal` is handled by a built-in converter, the same mechanism as [`@Convert`](#convert-your-own-converter). A `@Convert` on the field wins over it.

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
