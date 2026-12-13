package io.github.bgizdov.firestore.mapper.processor;

import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.MapAttribute;
import io.github.bgizdov.firestore.mapper.metadata.Metadata;
import org.junit.jupiter.api.Test;

import javax.tools.Diagnostic;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

class GenerationTest {

    static final String PERSON = """
            package com.example;

            import io.github.bgizdov.firestore.mapper.entity.Entity;
            import io.github.bgizdov.firestore.mapper.entity.Id;

            @Entity("person")
            public class Person {
                @Id
                private String personId;
            }
            """;

    static final String EMPLOYEE = """
            package com.example;

            import io.github.bgizdov.firestore.mapper.entity.Entity;
            import io.github.bgizdov.firestore.mapper.entity.Id;
            import io.github.bgizdov.firestore.mapper.entity.Parent;
            import io.github.bgizdov.firestore.mapper.entity.UpdateTime;
            import io.github.bgizdov.firestore.mapper.entity.Version;

            import java.time.Instant;
            import java.util.Date;
            import java.util.Map;

            @Entity("employees")
            public class Employee {
                @Id private String employeeId;
                @Parent(Person.class) private String personId;
                private Date joiningDate;
                private int salary;
                private Map<String, String> phoneNumbers;
                @UpdateTime private Date modifiedDate;
                @Version private Instant version;
            }
            """;

    static final String EMPLOYEE_METADATA = """
            package com.example;

            import io.github.bgizdov.firestore.mapper.metadata.Attribute;
            import io.github.bgizdov.firestore.mapper.metadata.Attributes;
            import io.github.bgizdov.firestore.mapper.metadata.MapAttribute;
            import io.github.bgizdov.firestore.mapper.metadata.Metadata;
            import java.time.Instant;
            import java.util.Date;
            import javax.annotation.processing.Generated;

            @Generated("io.github.bgizdov.firestore.mapper.processor.MetadataGenerator")
            @Metadata(Employee.class)
            public final class Employee_ {

                public static final Attribute<Employee, String> employeeId;
                public static final Attribute<Employee, String> personId;
                public static final Attribute<Employee, Date> joiningDate;
                public static final Attribute<Employee, Integer> salary;
                public static final MapAttribute<Employee, String, String> phoneNumbers;
                public static final Attribute<Employee, Date> modifiedDate;
                public static final Attribute<Employee, Instant> version;

                static {
                    employeeId = Attributes.attribute(Employee.class, "employeeId");
                    personId = Attributes.attribute(Employee.class, "personId");
                    joiningDate = Attributes.attribute(Employee.class, "joiningDate");
                    salary = Attributes.attribute(Employee.class, "salary");
                    phoneNumbers = Attributes.mapAttribute(Employee.class, "phoneNumbers");
                    modifiedDate = Attributes.attribute(Employee.class, "modifiedDate");
                    version = Attributes.attribute(Employee.class, "version");
                }

                private Employee_() {
                }
            }
            """;

    static InMemoryCompiler.Result compileEmployee() {
        return InMemoryCompiler.create()
                .source("com.example.Person", PERSON)
                .source("com.example.Employee", EMPLOYEE)
                .compile();
    }

    @Test
    void writesTheMetadataClass() {
        final InMemoryCompiler.Result result = compileEmployee();

        assertThat(result.success()).as(result.toString()).isTrue();
        assertThat(result.diagnostics(Diagnostic.Kind.WARNING)).as(result.toString()).isEmpty();
        assertThat(result.generated("com.example.Employee_")).isEqualTo(EMPLOYEE_METADATA);
        assertThat(result.generatedSources()).containsOnlyKeys("com.example.Employee_", "com.example.Person_");
    }

    @Test
    void generatedClassFillsItsOwnAttributes() throws Exception {
        final InMemoryCompiler.Result result = compileEmployee();
        final ClassLoader loader = result.classLoader();
        final Class<?> employee = loader.loadClass("com.example.Employee");
        final Class<?> metadata = loader.loadClass("com.example.Employee_");

        assertThat(metadata.getAnnotation(Metadata.class).value()).isEqualTo(employee);
        assertThat(Modifier.isFinal(metadata.getModifiers())).isTrue();
        final Constructor<?> constructor = metadata.getDeclaredConstructor();
        assertThat(Modifier.isPrivate(constructor.getModifiers())).isTrue();

        for (String name : List.of("employeeId", "personId", "joiningDate", "salary", "phoneNumbers", "modifiedDate", "version")) {
            final Field field = metadata.getDeclaredField(name);
            assertThat(field.getModifiers()).isEqualTo(Modifier.PUBLIC | Modifier.STATIC | Modifier.FINAL);
            final Attribute<?, ?> attribute = (Attribute<?, ?>) field.get(null);
            assertThat(attribute).as(name).isNotNull();
            assertThat(attribute.getField()).isEqualTo(employee.getDeclaredField(name));
            assertThat(attribute.getDeclaringType()).isEqualTo(employee);
            assertThat(attribute.getName()).isEqualTo(name);
        }
        assertThat(metadata.getDeclaredField("phoneNumbers").get(null)).isInstanceOf(MapAttribute.class);
        assertThat(metadata.getDeclaredField("salary").get(null)).isNotInstanceOf(MapAttribute.class);
    }

    static final String NOTE = """
            package com.example;

            import io.github.bgizdov.firestore.mapper.entity.CreateTime;
            import io.github.bgizdov.firestore.mapper.entity.Entity;
            import io.github.bgizdov.firestore.mapper.entity.Id;
            import io.github.bgizdov.firestore.mapper.entity.Parent;
            import io.github.bgizdov.firestore.mapper.entity.Version;

            import java.time.Instant;
            import java.util.Date;
            import java.util.List;
            import java.util.Map;

            @Entity("notes")
            public record Note(@Id String id, @Parent(Person.class) String personId, int stars, List<String> tags,
                               Map<String, Long> counts, @CreateTime Date created, @Version Instant version) {
                public static final String COLLECTION = "notes";

                public Note {
                    tags = tags == null ? null : List.copyOf(tags);
                }
            }
            """;

    static final String NOTE_METADATA = """
            package com.example;

            import io.github.bgizdov.firestore.mapper.metadata.Attribute;
            import io.github.bgizdov.firestore.mapper.metadata.Attributes;
            import io.github.bgizdov.firestore.mapper.metadata.MapAttribute;
            import io.github.bgizdov.firestore.mapper.metadata.Metadata;
            import java.time.Instant;
            import java.util.Date;
            import java.util.List;
            import javax.annotation.processing.Generated;

            @Generated("io.github.bgizdov.firestore.mapper.processor.MetadataGenerator")
            @Metadata(Note.class)
            public final class Note_ {

                public static final Attribute<Note, String> id;
                public static final Attribute<Note, String> personId;
                public static final Attribute<Note, Integer> stars;
                public static final Attribute<Note, List<String>> tags;
                public static final MapAttribute<Note, String, Long> counts;
                public static final Attribute<Note, Date> created;
                public static final Attribute<Note, Instant> version;

                static {
                    id = Attributes.attribute(Note.class, "id");
                    personId = Attributes.attribute(Note.class, "personId");
                    stars = Attributes.attribute(Note.class, "stars");
                    tags = Attributes.attribute(Note.class, "tags");
                    counts = Attributes.mapAttribute(Note.class, "counts");
                    created = Attributes.attribute(Note.class, "created");
                    version = Attributes.attribute(Note.class, "version");
                }

                private Note_() {
                }
            }
            """;

    @Test
    void aRecordEntityGetsAnAttributePerComponent() throws Exception {
        final InMemoryCompiler.Result result = InMemoryCompiler.create()
                .source("com.example.Person", PERSON)
                .source("com.example.Note", NOTE)
                .compile();

        assertThat(result.success()).as(result.toString()).isTrue();
        assertThat(result.diagnostics()).as(result.toString()).isEmpty();
        assertThat(result.generated("com.example.Note_")).isEqualTo(NOTE_METADATA);
        final ClassLoader loader = result.classLoader();
        final Class<?> note = loader.loadClass("com.example.Note");
        final Class<?> metadata = loader.loadClass("com.example.Note_");
        for (String name : List.of("id", "personId", "stars", "tags", "counts", "created", "version")) {
            final Attribute<?, ?> attribute = (Attribute<?, ?>) metadata.getDeclaredField(name).get(null);
            assertThat(attribute.getField()).isEqualTo(note.getDeclaredField(name));
            assertThat(attribute.getDeclaringType()).isEqualTo(note);
        }
    }

    @Test
    void everyNonStaticFieldGetsAnAttributeInDeclarationOrder() {
        final InMemoryCompiler.Result result = InMemoryCompiler.create().source("com.example.Audit", """
                package com.example;

                import io.github.bgizdov.firestore.mapper.entity.CreateTime;
                import io.github.bgizdov.firestore.mapper.entity.Entity;
                import io.github.bgizdov.firestore.mapper.entity.Id;
                import io.github.bgizdov.firestore.mapper.entity.Transient;

                @Entity("audit")
                public class Audit {
                    public static final String COLLECTION = "audit";
                    private static int counter;
                    private String zeta;
                    @Id private String id;
                    @CreateTime private java.util.Date createdAt;
                    @Transient private String note;
                    private transient String cache;
                    private String alpha;
                }
                """).compile();

        assertThat(result.success()).as(result.toString()).isTrue();
        assertThat(attributeLines(result.generated("com.example.Audit_"))).containsExactly(
                "Attribute<Audit, String> zeta",
                "Attribute<Audit, String> id",
                "Attribute<Audit, Date> createdAt",
                "Attribute<Audit, String> note",
                "Attribute<Audit, String> cache",
                "Attribute<Audit, String> alpha");
    }

    @Test
    void typesAreBoxedAndWrittenInFull() {
        final InMemoryCompiler.Result result = InMemoryCompiler.create()
                .source("com.example.model.Address", """
                        package com.example.model;

                        public class Address {
                            public static class Line {
                            }
                        }
                        """)
                .source("com.example.TypeUse", """
                        package com.example;

                        import java.lang.annotation.ElementType;
                        import java.lang.annotation.Target;

                        @Target(ElementType.TYPE_USE)
                        public @interface TypeUse {
                        }
                        """)
                .source("com.example.Holder", """
                        package com.example;

                        import com.example.model.Address;
                        import io.github.bgizdov.firestore.mapper.entity.Entity;
                        import io.github.bgizdov.firestore.mapper.entity.Id;

                        import java.util.List;
                        import java.util.Map;

                        @Entity("holder")
                        public class Holder {
                            @Id private @TypeUse String id;
                            private int count;
                            private boolean active;
                            private double ratio;
                            private long[] codes;
                            private List<Address> addresses;
                            private List<Address.Line> lines;
                            private List<? extends Number> numbers;
                            private List<? super Integer> sinks;
                            private List<?> anything;
                            private Map<String, List<Integer>> scores;
                            private Map<String, @TypeUse String> labels;
                            private Map<Long, String> byNumber;
                            @SuppressWarnings("rawtypes") private Map raw;
                            private Thread.State state;
                        }
                        """)
                .compile();

        assertThat(result.success()).as(result.toString()).isTrue();
        final String source = result.generated("com.example.Holder_");
        assertThat(attributeLines(source)).containsExactly(
                "Attribute<Holder, String> id",
                "Attribute<Holder, Integer> count",
                "Attribute<Holder, Boolean> active",
                "Attribute<Holder, Double> ratio",
                "Attribute<Holder, long[]> codes",
                "Attribute<Holder, List<Address>> addresses",
                "Attribute<Holder, List<Address.Line>> lines",
                "Attribute<Holder, List<? extends Number>> numbers",
                "Attribute<Holder, List<? super Integer>> sinks",
                "Attribute<Holder, List<?>> anything",
                "MapAttribute<Holder, String, List<Integer>> scores",
                "MapAttribute<Holder, String, String> labels",
                "Attribute<Holder, Map<Long, String>> byNumber",
                "Attribute<Holder, Map> raw",
                "Attribute<Holder, Thread.State> state");
        assertThat(source).contains("import com.example.model.Address;\n", "import java.util.List;\n", "import java.util.Map;\n")
                .doesNotContain("import java.lang.");
    }

    @Test
    void genericEntityIsRawAndTypeVariablesAreErasedOrWildcards() {
        final InMemoryCompiler.Result result = InMemoryCompiler.create().source("com.example.Box", """
                package com.example;

                import io.github.bgizdov.firestore.mapper.entity.Entity;
                import io.github.bgizdov.firestore.mapper.entity.Id;

                import java.util.List;
                import java.util.Map;

                @Entity("box")
                public class Box<T extends Number, U> {
                    @Id private String id;
                    private T value;
                    private U other;
                    private List<T> values;
                    private Map<String, T> byName;
                }
                """).compile();

        assertThat(result.success()).as(result.toString()).isTrue();
        assertThat(attributeLines(result.generated("com.example.Box_"))).containsExactly(
                "Attribute<Box, String> id",
                "Attribute<Box, Number> value",
                "Attribute<Box, Object> other",
                "Attribute<Box, List<?>> values",
                "MapAttribute<Box, String, Number> byName");
    }

    @Test
    void typeVariablesInTypeArgumentsAreWildcards() {
        final InMemoryCompiler.Result result = InMemoryCompiler.create().source("com.example.Node", """
                package com.example;

                import io.github.bgizdov.firestore.mapper.entity.Entity;
                import io.github.bgizdov.firestore.mapper.entity.Id;

                import java.util.List;
                import java.util.Map;

                @Entity("node")
                public class Node<T extends Comparable<T>> {
                    @Id private String id;
                    private T value;
                    private T[] values;
                    private List<Node<T>> children;
                    private List<? extends T> bounded;
                    private List<T[]> chunks;
                    private Map<String, List<T>> byName;
                }
                """).compile();

        assertThat(result.success()).as(result.toString()).isTrue();
        assertThat(attributeLines(result.generated("com.example.Node_"))).containsExactly(
                "Attribute<Node, String> id",
                "Attribute<Node, Comparable> value",
                "Attribute<Node, Comparable[]> values",
                "Attribute<Node, List<Node<?>>> children",
                "Attribute<Node, List<?>> bounded",
                "Attribute<Node, List<?>> chunks",
                "MapAttribute<Node, String, List<?>> byName");
    }

    @Test
    void typesTheMetadataClassCannotSeeAreWrittenAsObjectOrWildcard() {
        final InMemoryCompiler.Result result = InMemoryCompiler.create()
                .source("com.acme.base.Base", """
                        package com.acme.base;

                        public class Base {
                            protected static class Audit {
                            }

                            public static class Open {
                                protected static class Shut {
                                }
                            }
                        }
                        """)
                .source("com.acme.Order", """
                        package com.acme;

                        import io.github.bgizdov.firestore.mapper.entity.Entity;
                        import io.github.bgizdov.firestore.mapper.entity.Id;

                        import java.util.List;
                        import java.util.Map;

                        @Entity("orders")
                        public class Order extends com.acme.base.Base {
                            @Id private String id;
                            private Status status;
                            private Status[] history;
                            private List<Status> statuses;
                            private Map<String, Status> byName;
                            private Map<String, List<? extends Status>> bounded;
                            private Audit audit;
                            private Open open;
                            private Shared shared;
                            private Shared.Inner inner;
                            private Secret.Inner secretInner;

                            private enum Status {
                                NEW, DONE
                            }

                            static class Shared {
                                protected static class Inner {
                                }
                            }

                            private static class Secret {
                                public static class Inner {
                                }
                            }
                        }
                        """)
                .compile();

        assertThat(result.success()).as(result.toString()).isTrue();
        assertThat(result.diagnostics(Diagnostic.Kind.ERROR)).isEmpty();
        assertThat(attributeLines(result.generated("com.acme.Order_"))).containsExactly(
                "Attribute<Order, String> id",
                "Attribute<Order, Object> status",
                "Attribute<Order, Object> history",
                "Attribute<Order, List<?>> statuses",
                "MapAttribute<Order, String, Object> byName",
                "MapAttribute<Order, String, List<?>> bounded",
                "Attribute<Order, Object> audit",
                "Attribute<Order, Base.Open> open",
                "Attribute<Order, Order.Shared> shared",
                "Attribute<Order, Order.Shared.Inner> inner",
                "Attribute<Order, Object> secretInner");
    }

    @Test
    void nestedEntitiesAreNamedAfterTheirEnclosingClasses() throws Exception {
        final InMemoryCompiler.Result result = InMemoryCompiler.create().source("com.example.Outer", """
                package com.example;

                import io.github.bgizdov.firestore.mapper.entity.Entity;
                import io.github.bgizdov.firestore.mapper.entity.Id;

                public class Outer {
                    @Entity("inner")
                    public static class Inner {
                        @Id private String id;

                        @Entity("deep")
                        public static class Deep {
                            @Id private String id;
                        }
                    }
                }
                """).compile();

        assertThat(result.success()).as(result.toString()).isTrue();
        assertThat(result.generatedSources()).containsOnlyKeys("com.example.Outer_Inner_", "com.example.Outer_Inner_Deep_");
        assertThat(result.generated("com.example.Outer_Inner_"))
                .contains("@Metadata(Outer.Inner.class)\npublic final class Outer_Inner_ {\n")
                .contains("public static final Attribute<Outer.Inner, String> id;\n")
                .contains("id = Attributes.attribute(Outer.Inner.class, \"id\");\n")
                .contains("private Outer_Inner_() {\n");
        assertThat(result.generated("com.example.Outer_Inner_Deep_"))
                .contains("public static final Attribute<Outer.Inner.Deep, String> id;\n");
        final Object id = result.classLoader().loadClass("com.example.Outer_Inner_Deep_").getField("id").get(null);
        assertThat(((Attribute<?, ?>) id).getDeclaringType().getName()).isEqualTo("com.example.Outer$Inner$Deep");
    }

    @Test
    void suffixOptionChangesTheName() {
        final InMemoryCompiler.Result result = InMemoryCompiler.create()
                .option("-Afirestore.mapper.metadataSuffix=Fields")
                .source("com.example.Person", PERSON)
                .compile();

        assertThat(result.success()).as(result.toString()).isTrue();
        assertThat(result.generatedSources()).containsOnlyKeys("com.example.PersonFields");
        assertThat(result.generated("com.example.PersonFields"))
                .contains("public final class PersonFields {\n")
                .contains("private PersonFields() {\n");
    }

    @Test
    void invalidSuffixIsAnError() {
        for (String suffix : List.of("a-b", "")) {
            final InMemoryCompiler.Result result = InMemoryCompiler.create()
                    .option("-Afirestore.mapper.metadataSuffix=" + suffix)
                    .source("com.example.Person", PERSON)
                    .compile();

            assertThat(result.success()).isFalse();
            assertThat(result.messages(Diagnostic.Kind.ERROR)).containsExactly(
                    "-Afirestore.mapper.metadataSuffix=" + suffix + " is not valid: the suffix must be one or more characters allowed in a Java identifier");
            assertThat(result.generatedSources()).isEmpty();
        }
    }

    @Test
    void clashingSimpleNamesAreWrittenQualified() {
        final InMemoryCompiler.Result result = InMemoryCompiler.create()
                .source("com.other.Date", "package com.other;\npublic class Date {\n}\n")
                .source("com.other.Attribute", "package com.other;\npublic class Attribute {\n}\n")
                .source("com.example.Integer", "package com.example;\npublic class Integer {\n}\n")
                .source("com.example.Clash", """
                        package com.example;

                        import io.github.bgizdov.firestore.mapper.entity.Entity;
                        import io.github.bgizdov.firestore.mapper.entity.Id;

                        @Entity("clash")
                        public class Clash {
                            @Id private String id;
                            private java.util.Date first;
                            private com.other.Date second;
                            private com.other.Attribute attribute;
                            private int count;
                            private com.example.Integer local;
                            private String Attributes;
                            private String Clash;
                            private String io;
                            private java.util.Map<String, String> notes;
                        }
                        """)
                .compile();

        assertThat(result.success()).as(result.toString()).isTrue();
        final String source = result.generated("com.example.Clash_");
        assertThat(attributeLines(source)).containsExactly(
                "Attribute<Clash, String> id",
                "Attribute<Clash, Date> first",
                "Attribute<Clash, com.other.Date> second",
                "Attribute<Clash, com.other.Attribute> attribute",
                "Attribute<Clash, java.lang.Integer> count",
                "Attribute<Clash, Integer> local",
                "Attribute<Clash, String> Attributes",
                "Attribute<Clash, String> Clash",
                "Attribute<Clash, String> io",
                "MapAttribute<Clash, String, String> notes");
        // a field named Attributes hides the class and a field named io the package, so the factories are imported
        assertThat(source).contains(
                "import javax.annotation.processing.Generated;\n\n"
                        + "import static io.github.bgizdov.firestore.mapper.metadata.Attributes.attribute;\n"
                        + "import static io.github.bgizdov.firestore.mapper.metadata.Attributes.mapAttribute;\n\n",
                "Attributes = attribute(Clash.class, \"Attributes\");\n",
                "io = attribute(Clash.class, \"io\");\n",
                "notes = mapAttribute(Clash.class, \"notes\");\n");
    }

    @Test
    void aFieldTypeNamedAttributesMakesTheFactoriesStaticImports() {
        final InMemoryCompiler.Result result = InMemoryCompiler.create()
                .source("com.other.Attributes", "package com.other;\npublic class Attributes {\n}\n")
                .source("com.example.Box", """
                        package com.example;

                        import io.github.bgizdov.firestore.mapper.entity.Entity;
                        import io.github.bgizdov.firestore.mapper.entity.Id;

                        @Entity("box")
                        public class Box {
                            private com.other.Attributes extra;
                            @Id private String id;
                            private String io;
                        }
                        """)
                .compile();

        assertThat(result.success()).as(result.toString()).isTrue();
        assertThat(result.generated("com.example.Box_"))
                .contains("import com.other.Attributes;\n", "import static io.github.bgizdov.firestore.mapper.metadata.Attributes.attribute;\n",
                        "io = attribute(Box.class, \"io\");\n")
                .doesNotContain("mapAttribute");
    }

    @Test
    void entityWithoutFieldsOfItsOwnStillGetsAClass() {
        final InMemoryCompiler.Result result = InMemoryCompiler.create()
                .source("com.example.Vehicle", """
                        package com.example;

                        import io.github.bgizdov.firestore.mapper.entity.Entity;
                        import io.github.bgizdov.firestore.mapper.entity.Id;

                        @Entity("vehicle")
                        public class Vehicle {
                            @Id private String id;
                        }
                        """)
                .source("com.example.Truck", """
                        package com.example;

                        import io.github.bgizdov.firestore.mapper.entity.Entity;

                        @Entity("truck")
                        public class Truck extends Vehicle {
                        }
                        """)
                .compile();

        assertThat(result.success()).as(result.toString()).isTrue();
        assertThat(result.generated("com.example.Truck_")).isEqualTo("""
                package com.example;

                import io.github.bgizdov.firestore.mapper.metadata.Metadata;
                import javax.annotation.processing.Generated;

                @Generated("io.github.bgizdov.firestore.mapper.processor.MetadataGenerator")
                @Metadata(Truck.class)
                public final class Truck_ {

                    private Truck_() {
                    }
                }
                """);
    }

    @Test
    void entityInTheDefaultPackage() {
        final InMemoryCompiler.Result result = InMemoryCompiler.create().source("Thing", """
                import io.github.bgizdov.firestore.mapper.entity.Entity;
                import io.github.bgizdov.firestore.mapper.entity.Id;

                @Entity("thing")
                public class Thing {
                    @Id private String id;
                }
                """).compile();

        assertThat(result.success()).as(result.toString()).isTrue();
        assertThat(result.generated("Thing_")).startsWith("import io.github.bgizdov.firestore.mapper.metadata.Attribute;\n");
    }

    @Test
    void privateNestedEntityIsSkippedWithAWarning() {
        final InMemoryCompiler.Result result = InMemoryCompiler.create().source("com.example.Host", """
                package com.example;

                import io.github.bgizdov.firestore.mapper.entity.Entity;
                import io.github.bgizdov.firestore.mapper.entity.Id;

                public class Host {
                    @Entity("hidden")
                    private static class Hidden {
                        @Id private String id;
                    }
                }
                """).compile();

        assertThat(result.success()).as(result.toString()).isTrue();
        assertThat(result.messages(Diagnostic.Kind.WARNING)).containsExactly(
                "Not generating com.example.Host_Hidden_: entity com.example.Host.Hidden is private or nested in a private class");
        assertThat(result.generatedSources()).isEmpty();
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.CsvSource(delimiter = '|', value = {
            "requires firestore.mapper;|false",
            "requires firestore.mapper; requires static java.compiler;|true",
            "requires firestore.mapper; requires java.se;|true"})
    void namedModuleGetsGeneratedOnlyWhenItReadsJavaCompiler(final String requires, final boolean annotated,
                                                             @org.junit.jupiter.api.io.TempDir final java.nio.file.Path dir)
            throws Exception {
        final InMemoryCompiler.Result result = InMemoryCompiler.create()
                .libraryOnModulePath(dir)
                .source("module-info", "module com.acme { " + requires + " }\n")
                .source("com.acme.Emp", """
                        package com.acme;

                        import io.github.bgizdov.firestore.mapper.entity.Entity;
                        import io.github.bgizdov.firestore.mapper.entity.Id;

                        @Entity("emps")
                        public class Emp {
                            @Id private String id;
                        }
                        """)
                .compile();

        assertThat(result.success()).as(result.toString()).isTrue();
        assertThat(result.diagnostics()).isEmpty();
        final String source = result.generated("com.acme.Emp_");
        if (annotated) {
            assertThat(source).contains("import javax.annotation.processing.Generated;\n",
                    "@Generated(\"io.github.bgizdov.firestore.mapper.processor.MetadataGenerator\")\n@Metadata");
        } else {
            assertThat(source).doesNotContain("import javax.annotation.processing.Generated;")
                    .contains("// Generated(\"io.github.bgizdov.firestore.mapper.processor.MetadataGenerator\"):"
                            + " @Generated is left out because module com.acme does not read java.compiler\n@Metadata(Emp.class)\n");
        }
    }

    static List<String> attributeLines(final String source) {
        final Matcher matcher = Pattern.compile("public static final (.+);").matcher(source);
        final List<String> lines = new java.util.ArrayList<>();
        while (matcher.find()) {
            lines.add(matcher.group(1));
        }
        return lines;
    }
}
