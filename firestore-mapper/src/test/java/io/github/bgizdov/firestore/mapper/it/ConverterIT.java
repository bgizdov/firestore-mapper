package io.github.bgizdov.firestore.mapper.it;

import static io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder.collection;
import static org.assertj.core.api.Assertions.assertThat;

import com.google.cloud.Timestamp;
import io.github.bgizdov.firestore.mapper.it.entity.Money;
import io.github.bgizdov.firestore.mapper.it.entity.Product;
import io.github.bgizdov.firestore.mapper.it.entity.Product_;
import io.github.bgizdov.firestore.mapper.metadata.SetAttribute;
import io.github.bgizdov.firestore.mapper.metadata.UpdateAttribute;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

class ConverterIT extends EmulatorTestSupport {

    private static final String PATH = "product/p1";

    private Product product() {
        final Product product = new Product();
        product.setId("p1");
        product.setName("Widget");
        product.setPrice(new Money(1234, "EUR"));
        product.setHistory(List.of(new Money(1, "EUR"), new Money(2, "USD")));
        product.setRegional(Map.of("de", new Money(300, "EUR")));
        product.setReleasedAt(Instant.ofEpochSecond(1_700_000_000, 123_456_000));
        product.setWeight(new BigDecimal("1.5"));
        product.setStock(7);
        product.setRating(4.5);
        product.setCategory("tools");
        return product;
    }

    @Test
    void productRoundTrip() {
        final Product product = product();
        service.create(product);

        final Map<String, Object> raw = rawDocument(PATH);
        assertThat(raw.get("price")).isEqualTo("EUR:1234");
        assertThat(raw.get("history")).isEqualTo(List.of("EUR:1", "USD:2"));
        assertThat(raw.get("regional")).isEqualTo(Map.of("de", "EUR:300"));
        assertThat(raw.get("releasedAt")).isInstanceOf(Timestamp.class);
        assertThat(raw.get("weight")).isInstanceOf(Double.class).isEqualTo(1.5);

        assertThat(service.findById(collection(Product.class).withId("p1")).get()).isEqualTo(product);
    }

    @Test
    void attributeWriteUsesConverter() {
        service.create(product());

        service.update(UpdateAttribute.<Product, String, String>withKeys(Product_.id, "p1")
            .update(Product_.price, new Money(999, "GBP")));
        assertThat(rawDocument(PATH).get("price")).isEqualTo("GBP:999");

        service.writeInBatch(batch -> batch.set(SetAttribute.<Product, String, String>withKeys(Product_.id, "p1")
            .set(Product_.price, new Money(5, "USD"))));
        assertThat(rawDocument(PATH).get("price")).isEqualTo("USD:5");
        assertThat(service.findById(collection(Product.class).withId("p1")).get().getPrice())
            .isEqualTo(new Money(5, "USD"));
    }

    @Test
    void instantPrecisionDropsBelowMicroseconds() {
        final Product product = product();
        product.setReleasedAt(Instant.ofEpochSecond(1_700_000_000, 123_456_789));
        service.create(product);

        assertThat(service.findById(collection(Product.class).withId("p1")).get().getReleasedAt())
            .isEqualTo(Instant.ofEpochSecond(1_700_000_000, 123_456_000));
    }

    @Test
    void filtersOnConvertedAndInstantFields() {
        service.create(product());
        final Product other = product();
        other.setId("p2");
        other.setPrice(new Money(50, "USD"));
        other.setReleasedAt(Instant.ofEpochSecond(1_600_000_000));
        service.create(other);

        assertThat(service.find(collection(Product.class).whereEqualTo(Product_.price, new Money(1234, "EUR"))))
            .extracting(Product::getId).containsExactly("p1");
        assertThat(service.find(collection(Product.class)
            .whereIn(Product_.price, List.of(new Money(50, "USD"), new Money(1, "XXX")))))
            .extracting(Product::getId).containsExactly("p2");
        assertThat(service.find(collection(Product.class)
            .whereGreaterThan(Product_.releasedAt, Instant.ofEpochSecond(1_650_000_000))))
            .extracting(Product::getId).containsExactly("p1");
        assertThat(service.find(collection(Product.class)
            .whereArrayContains(Product_.history, new Money(2, "USD"))))
            .extracting(Product::getId).containsExactlyInAnyOrder("p1", "p2");
        assertThat(service.find(collection(Product.class)
            .whereEqualTo(Product_.weight, new BigDecimal("1.5"))))
            .extracting(Product::getId).containsExactlyInAnyOrder("p1", "p2");
    }
}
