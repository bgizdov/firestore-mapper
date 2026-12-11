package io.github.bgizdov.firestore.mapper.provider.firestore.page;

import static com.google.cloud.firestore.Query.Direction.ASCENDING;
import static com.google.cloud.firestore.Query.Direction.DESCENDING;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.cloud.NoCredentials;
import com.google.cloud.Timestamp;
import com.google.cloud.firestore.Blob;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.FirestoreOptions;
import com.google.cloud.firestore.GeoPoint;
import io.github.bgizdov.firestore.mapper.provider.firestore.query.Ordering;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PageTokenTest {

    private static final List<Ordering> AGE_ASC = List.of(new Ordering("age", ASCENDING));

    private Firestore firestore;

    @BeforeEach
    void setUp() {
        firestore = FirestoreOptions.newBuilder()
            .setProjectId("unit").setHost("localhost:1")
            .setCredentials(NoCredentials.getInstance()).build().getService();
    }

    @AfterEach
    void tearDown() throws Exception {
        firestore.close();
    }

    private PageToken ageToken() {
        return new PageToken(AGE_ASC, List.of(30L), firestore.document("person/p3"));
    }

    @Test
    void roundTripsEveryValueType() {
        final List<Object> values = Arrays.asList(
            null, true, false, 42L, 1.5d, "sé中",
            Timestamp.ofTimeSecondsAndNanos(1_700_000_000L, 123),
            firestore.document("person/p1"),
            Blob.fromBytes(new byte[] {0, 1, (byte) 255}),
            new GeoPoint(42.5, -71.25));
        final List<Ordering> orderings = new ArrayList<>();
        for (int i = 0; i < values.size(); i++) {
            orderings.add(new Ordering("field" + i + ".nested", i % 2 == 0 ? ASCENDING : DESCENDING));
        }
        final PageToken token = new PageToken(orderings, values, firestore.document("person/p1/employee/e1"));

        final PageToken decoded = PageToken.decode(token.encode(), orderings, firestore);

        assertThat(decoded).isEqualTo(token);
        assertThat(decoded.values()).containsExactlyElementsOf(values);
        assertThat(decoded.document().getPath()).isEqualTo("person/p1/employee/e1");
    }

    @Test
    void urlSafeWithoutPadding() {
        // a value whose bytes force '+', '/' and padding in plain Base64
        final PageToken token = new PageToken(AGE_ASC, List.of("ÿþ?>~"), firestore.document("person/pÿ"));
        for (int extra = 0; extra < 3; extra++) {
            final PageToken padded = new PageToken(AGE_ASC, List.of("x".repeat(extra) + "?>~ÿ"),
                firestore.document("person/p1"));
            assertThat(padded.encode()).matches("^[A-Za-z0-9_-]+$");
        }
        assertThat(token.encode()).matches("^[A-Za-z0-9_-]+$");
    }

    @Test
    void garbageRejected() {
        assertInvalid("not a token at all!");
        assertInvalid(Base64.getUrlEncoder().withoutPadding().encodeToString(new byte[] {1, 2, 3, 4, 5, 6, 7, 8, 9}));
    }

    @Test
    void emptyRejected() {
        assertInvalid("");
    }

    @Test
    void truncatedRejected() {
        final String token = ageToken().encode();
        for (int cut = 1; cut < token.length(); cut++) {
            assertInvalid(token.substring(0, token.length() - cut));
        }
    }

    @Test
    void trailingBytesRejected() {
        final byte[] valid = Base64.getUrlDecoder().decode(ageToken().encode());
        final byte[] longer = Arrays.copyOf(valid, valid.length + 1);
        assertInvalid(Base64.getUrlEncoder().withoutPadding().encodeToString(longer));
    }

    @Test
    void unknownVersionRejected() throws IOException {
        final byte[] valid = Base64.getUrlDecoder().decode(ageToken().encode());
        valid[0] = 2;
        assertInvalid(Base64.getUrlEncoder().withoutPadding().encodeToString(valid));
    }

    @Test
    void unknownTagRejected() throws IOException {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        final DataOutputStream out = new DataOutputStream(bytes);
        out.writeByte(1);
        out.writeInt(1);
        out.writeUTF("age");
        out.writeByte(0);
        out.writeInt(1);
        out.writeByte(99);
        out.writeUTF("person/p1");
        assertInvalid(Base64.getUrlEncoder().withoutPadding().encodeToString(bytes.toByteArray()));
    }

    @Test
    void tooManyOrderingsRejected() throws IOException {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        final DataOutputStream out = new DataOutputStream(bytes);
        out.writeByte(1);
        out.writeInt(101);
        for (int i = 0; i < 101; i++) {
            out.writeUTF("f" + i);
            out.writeByte(0);
        }
        out.writeInt(0);
        out.writeUTF("person/p1");
        assertInvalid(Base64.getUrlEncoder().withoutPadding().encodeToString(bytes.toByteArray()));
    }

    @Test
    void orderingMismatchRejected() {
        final String token = ageToken().encode();

        assertThatThrownBy(() -> PageToken.decode(token, List.of(new Ordering("age", DESCENDING)), firestore))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("Page token does not match the query's ordering");
        assertThatThrownBy(() -> PageToken.decode(token, List.of(new Ordering("name", ASCENDING)), firestore))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("Page token does not match the query's ordering");
        assertThatThrownBy(() -> PageToken.decode(token,
                List.of(new Ordering("age", ASCENDING), new Ordering("name", ASCENDING)), firestore))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("Page token does not match the query's ordering");
    }

    @Test
    void documentIdValueMustBeTheDocument() {
        final List<Ordering> byId = List.of(new Ordering("__name__", ASCENDING));
        final String valid = new PageToken(byId, List.of(firestore.document("person/p3")),
            firestore.document("person/p3")).encode();
        assertThat(PageToken.decode(valid, byId, firestore).values())
            .containsExactly(firestore.document("person/p3"));

        for (final Object smuggled : Arrays.asList("p9", 9L, null, firestore.document("person/p9"))) {
            final String token = new PageToken(byId, Arrays.asList(smuggled), firestore.document("person/p3")).encode();
            assertThatThrownBy(() -> PageToken.decode(token, byId, firestore))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Invalid page token")
                .hasNoCause();
        }
    }

    @Test
    void messageNeverContainsToken() {
        final String valid = ageToken().encode();
        for (final String token : List.of(valid, valid.substring(0, valid.length() - 3), "garbage-token", "Q")) {
            assertThatThrownBy(() -> PageToken.decode(token, List.of(new Ordering("x", DESCENDING)), firestore))
                .isInstanceOf(IllegalArgumentException.class)
                .satisfies(e -> {
                    assertThat(e.getMessage()).doesNotContain(token);
                    assertThat(e.getCause()).isNull();
                });
        }
    }

    @Test
    void unsupportedValueRejectedOnEncode() {
        final PageToken token = new PageToken(AGE_ASC, List.of(List.of(1L)), firestore.document("person/p1"));
        assertThatThrownBy(token::encode).isInstanceOf(IllegalArgumentException.class);
    }

    private void assertInvalid(final String token) {
        assertThatThrownBy(() -> PageToken.decode(token, AGE_ASC, firestore))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("Invalid page token")
            .hasNoCause();
    }
}
