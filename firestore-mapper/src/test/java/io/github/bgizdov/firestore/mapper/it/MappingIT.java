package io.github.bgizdov.firestore.mapper.it;

import static io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder.collection;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.cloud.Timestamp;
import io.github.bgizdov.firestore.mapper.entity.EntityDeclarationException;
import io.github.bgizdov.firestore.mapper.it.entity.Audit;
import io.github.bgizdov.firestore.mapper.it.entity.Circle;
import io.github.bgizdov.firestore.mapper.it.entity.Holder;
import io.github.bgizdov.firestore.mapper.it.entity.Shape;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

class MappingIT extends EmulatorTestSupport {

    private static Map<String, Object> expected(final Object... keysAndValues) {
        final Map<String, Object> map = new HashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            map.put((String) keysAndValues[i], keysAndValues[i + 1]);
        }
        return map;
    }

    private Map<String, Object> assertStored(final String path, final Map<String, Object> expected,
                                             final String... timestampKeys) {
        final Map<String, Object> raw = rawDocument(path);
        assertThat(raw).isNotNull();
        final Set<String> keys = new HashSet<>(expected.keySet());
        keys.addAll(Arrays.asList(timestampKeys));
        assertThat(raw).containsOnlyKeys(keys.toArray(new String[0]));
        for (final String key : timestampKeys) {
            assertThat(raw.get(key)).as(key).isInstanceOf(Timestamp.class);
        }
        final Map<String, Object> rest = new HashMap<>(raw);
        rest.keySet().removeAll(Arrays.asList(timestampKeys));
        assertThat(rest).isEqualTo(expected);
        return raw;
    }

    private Audit audit(final BigDecimal amount) {
        final Audit a = new Audit();
        a.setId("a1");
        a.setDisplayName("x");
        a.setAmount(amount);
        return a;
    }

    @Test
    void localDateTimeCreateAndUpdateTime() {
        service.create(audit(null));

        final Map<String, Object> raw = assertStored("audit/a1",
            expected("id", "a1", "displayName", "x", "amount", null), "createdAt", "updatedAt");
        assertThat(raw.get("createdAt")).isEqualTo(raw.get("updatedAt"));
        final Audit read = service.findById(collection(Audit.class).withId("a1")).get();
        assertThat(read.getCreatedAt()).isNotNull();
        assertThat(read.getUpdatedAt()).isNotNull();
    }

    @Test
    void bigDecimalExactDoubleRoundTrips() {
        service.create(audit(new BigDecimal("12.5")));

        assertStored("audit/a1", expected("id", "a1", "displayName", "x", "amount", 12.5d),
            "createdAt", "updatedAt");
        final Audit read = service.findById(collection(Audit.class).withId("a1")).get();
        assertThat(read.getAmount()).isEqualByComparingTo(new BigDecimal("12.5"));
    }

    @Test
    void bigDecimalInexactThrows() {
        // not equal to the BigDecimal of its nearest double, so it cannot be stored exactly
        assertThatThrownBy(() -> service.create(audit(new BigDecimal("0.10000000000000000001"))))
            .isExactlyInstanceOf(EntityDeclarationException.class)
            .hasMessageContaining("BigDecimal value 0.10000000000000000001 cannot be stored exactly as a double");

        assertThat(rawDocument("audit/a1")).isNull();
    }

    @Test
    void bigDecimalDecimalLiteralStoredAsNearestDouble() {
        // 0.1 is not exactly representable, but BigDecimal.valueOf(0.1d) equals it, so 1.6.x accepts it
        service.create(audit(new BigDecimal("0.1")));

        assertStored("audit/a1", expected("id", "a1", "displayName", "x", "amount", 0.1d),
            "createdAt", "updatedAt");
        final Audit read = service.findById(collection(Audit.class).withId("a1")).get();
        assertThat(read.getAmount()).isEqualByComparingTo(new BigDecimal("0.1"));
    }

    private Holder holder(final Shape shape) {
        final Holder h = new Holder();
        h.setId("h1");
        h.setShape(shape);
        return h;
    }

    private Circle circle(final String id) {
        final Circle c = new Circle();
        c.setId(id);
        c.setKind("round");
        c.setRadius(2.5d);
        return c;
    }

    @Test
    void typeResolverPicksSubclass() {
        service.create(holder(circle("s1")));

        assertStored("holder/h1", expected("id", "h1", "shape", expected("id", "s1", "kind", "round", "radius", 2.5d)));
        final Holder read = service.findById(collection(Holder.class).withId("h1")).get();
        assertThat(read.getShape()).isExactlyInstanceOf(Circle.class);
        assertThat(((Circle) read.getShape()).getRadius()).isEqualTo(2.5d);
    }

    @Test
    void typeResolverFallsBackToBase() {
        final Shape square = new Shape();
        square.setId("s2");
        square.setKind("square");
        service.create(holder(square));

        assertStored("holder/h1", expected("id", "h1", "shape", expected("id", "s2", "kind", "square")));
        final Holder read = service.findById(collection(Holder.class).withId("h1")).get();
        assertThat(read.getShape()).isExactlyInstanceOf(Shape.class);
        assertThat(read.getShape().getKind()).isEqualTo("square");
    }

    @Test
    void typeResolverPicksSubclassTopLevel() throws Exception {
        // a Circle cannot be created through the service (see typeResolverSubclassHasNoEntityAnnotation),
        // so the document is stored with the plain SDK and read through the service
        final Map<String, Object> doc = expected("id", "s1", "kind", "round", "radius", 2.5d);
        firestore.document("shape/s1").set(doc).get();

        final Optional<Shape> read = service.findById(collection(Shape.class).withId("s1"));

        assertThat(read).isPresent();
        assertThat(read.get()).isExactlyInstanceOf(Circle.class);
        assertThat(read.get().getId()).isEqualTo("s1");
        assertThat(((Circle) read.get()).getRadius()).isEqualTo(2.5d);
        assertThat(rawDocument("shape/s1")).isEqualTo(doc);
    }

    @Test
    void typeResolverSubclassHasNoEntityAnnotation() {
        assertThatThrownBy(() -> service.create(circle("s1")))
            .isExactlyInstanceOf(EntityDeclarationException.class)
            .hasMessageContaining("No annotation found for Entity: class io.github.bgizdov.firestore.mapper.it.entity.Circle");

        assertThat(rawDocument("shape/s1")).isNull();
    }

    @Test
    void typeResolverFallsBackToBaseTopLevel() {
        final Shape square = new Shape();
        square.setId("s2");
        square.setKind("square");
        service.create(square);

        assertStored("shape/s2", expected("id", "s2", "kind", "square"));
        final Optional<Shape> read = service.findById(collection(Shape.class).withId("s2"));
        assertThat(read).isPresent();
        assertThat(read.get()).isExactlyInstanceOf(Shape.class);
        assertThat(read.get().getKind()).isEqualTo("square");
    }
}
