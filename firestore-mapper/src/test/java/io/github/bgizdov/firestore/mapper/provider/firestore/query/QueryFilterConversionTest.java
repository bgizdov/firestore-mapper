package io.github.bgizdov.firestore.mapper.provider.firestore.query;

import static io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder.collection;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import com.google.cloud.NoCredentials;
import com.google.cloud.Timestamp;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.FirestoreOptions;
import com.google.cloud.firestore.Query;
import io.github.bgizdov.firestore.mapper.it.entity.Money;
import io.github.bgizdov.firestore.mapper.it.entity.Product;
import io.github.bgizdov.firestore.mapper.it.entity.Product_;
import io.github.bgizdov.firestore.mapper.metadata.MetadataProcessor;
import io.github.bgizdov.firestore.mapper.util.ClassMapper;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Attribute filters convert their values; String-named filters never do. */
class QueryFilterConversionTest {

    private static Firestore firestore;
    private static Query base;

    @BeforeAll
    static void setUp() {
        MetadataProcessor.init("io.github.bgizdov.firestore.mapper.it.entity");
        // never connects: the queries are only built and compared
        firestore = FirestoreOptions.newBuilder()
            .setProjectId("unit")
            .setHost("localhost:1")
            .setCredentials(NoCredentials.getInstance())
            .build()
            .getService();
        base = firestore.collection("product");
    }

    @AfterAll
    static void tearDown() throws Exception {
        firestore.close();
    }

    @SuppressWarnings("unchecked")
    private static Query built(final io.github.bgizdov.firestore.mapper.query.Query<Product> query) {
        return ((QueryBuilder<Product>) query).build(base);
    }

    private static final Money MONEY = new Money(1234, "EUR");

    @Test
    void convertedFieldFilterValueIsConverted() {
        final Query built = built(collection(Product.class).whereEqualTo(Product_.price, MONEY));

        assertEquals(base.whereEqualTo("price", "EUR:1234"), built);
    }

    @Test
    void whereInConvertsEachElement() {
        final Query built = built(collection(Product.class)
            .whereIn(Product_.price, List.of(MONEY, new Money(5, "USD"))));

        assertEquals(base.whereIn("price", List.of("EUR:1234", "USD:5")), built);
    }

    @Test
    void whereNotInConvertsEachElement() {
        final Query built = built(collection(Product.class)
            .whereNotIn(Product_.price, List.of(MONEY)));

        assertEquals(base.whereNotIn("price", List.of("EUR:1234")), built);
    }

    @Test
    void arrayContainsUsesTheElementConverter() {
        final Query built = built(collection(Product.class).whereArrayContains(Product_.history, MONEY));

        assertEquals(base.whereArrayContains("history", "EUR:1234"), built);
    }

    @Test
    void arrayContainsAnyConvertsEachElement() {
        final Query built = built(collection(Product.class)
            .whereArrayContainsAny(Product_.history, List.of(MONEY, new Money(5, "USD"))));

        assertEquals(base.whereArrayContainsAny("history", List.of("EUR:1234", "USD:5")), built);
    }

    @Test
    void instantFilterValueBecomesTimestamp() {
        final Instant instant = Instant.ofEpochSecond(1_700_000_000, 123_456_000);

        final Query built = built(collection(Product.class).whereGreaterThan(Product_.releasedAt, instant));

        assertEquals(base.whereGreaterThan("releasedAt", Timestamp.ofTimeSecondsAndNanos(1_700_000_000, 123_456_000)),
            built);
    }

    @Test
    void bigDecimalFilterValueBecomesDouble() {
        final Query built = built(collection(Product.class)
            .whereEqualTo(Product_.weight, new BigDecimal("1.5")));

        assertEquals(base.whereEqualTo("weight", 1.5d), built);
    }

    @Test
    void plainFieldFilterValueUntouched() {
        final Object value = "x";

        assertSame(value, ClassMapper.getBeanMapper(Product.class).toFilterValue("name", value));
        assertEquals(base.whereEqualTo("name", "x"),
            built(collection(Product.class).whereEqualTo(Product_.name, "x")));
    }

    @Test
    void stringFieldFilterUntouched() {
        final Query built = built(collection(Product.class).whereEqualTo("price", "raw"));

        assertEquals(base.whereEqualTo("price", "raw"), built);
    }
}
