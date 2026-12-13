package io.github.bgizdov.firestore.mapper.metadata;

import io.github.bgizdov.firestore.mapper.entity.TestClass;
import io.github.bgizdov.firestore.mapper.provider.firestore.PersistenceServiceFactory;
import io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder;
import io.github.bgizdov.firestore.mapper.query.Aggregation;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** A metadata class that was never filled leaves its attributes null; the library says so instead of a bare NPE. */
class NullAttributeTest {

    private static final String MESSAGE =
            "metadata attribute is null; is the metadata class filled with Attributes? See docs/entities.md";

    private static final Attribute<TestClass, String> NO_ATTRIBUTE = null;
    private static final MapAttribute<TestClass, String, String> NO_MAP_ATTRIBUTE = null;

    private static void assertClear(final org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
        assertThatThrownBy(call).isExactlyInstanceOf(NullPointerException.class).hasMessage(MESSAGE);
    }

    @Test
    void requireFilledReturnsTheAttribute() {
        final Attribute<TestClass, String> attribute = Attributes.attribute(TestClass.class, "testId");

        assertThat(Attributes.requireFilled(attribute)).isSameAs(attribute);
    }

    @Test
    void requireFilledRejectsNull() {
        assertClear(() -> Attributes.requireFilled(null));
    }

    @Test
    void attributeValuesRejectNull() {
        assertClear(() -> AttributeValue.of(NO_ATTRIBUTE, "x"));
        assertClear(() -> AttributeValue.with(NO_ATTRIBUTE, "x"));
        assertClear(() -> AttributeValue.with(NO_MAP_ATTRIBUTE, "k", "v"));
        assertClear(() -> AttributeValue.with(TestClass_Holder.ID, "x").with(NO_ATTRIBUTE, "y"));
        assertClear(() -> MapAttributeValue.of(NO_MAP_ATTRIBUTE, "k", "v"));
        assertClear(() -> MapAttributeValue.of(NO_MAP_ATTRIBUTE, Map.of("k", "v")));
    }

    @Test
    void writeAttributesRejectNull() {
        assertClear(() -> SetAttribute.withKeys(NO_ATTRIBUTE, "x"));
        assertClear(() -> SetAttribute.withKeys(TestClass_Holder.ID, "x").set(NO_ATTRIBUTE, "y"));
        assertClear(() -> UpdateAttribute.withKeys(TestClass_Holder.ID, "x").update(NO_ATTRIBUTE, "y"));
        assertClear(() -> UpdateAttribute.withKeys(TestClass_Holder.ID, "x").updateFieldValue(NO_ATTRIBUTE, () -> "y"));
        assertClear(() -> RemoveAttribute.withKeys(NO_ATTRIBUTE, "x"));
        assertClear(() -> RemoveAttribute.withKeys(TestClass_Holder.ID, "x").remove(NO_ATTRIBUTE));
        assertClear(() -> RemoveAttribute.withKeys(TestClass_Holder.ID, "x").removeMap(NO_MAP_ATTRIBUTE));
        assertClear(() -> RemoveAttribute.withKeys(TestClass_Holder.ID, "x").removeMapKey(NO_MAP_ATTRIBUTE, "k"));
    }

    @Test
    void queriesRejectNull() {
        assertClear(() -> QueryBuilder.collection(TestClass.class).whereEqualTo(NO_ATTRIBUTE, "x"));
        assertClear(() -> QueryBuilder.collection(TestClass.class).whereEqualTo(NO_MAP_ATTRIBUTE, "k", "v"));
        assertClear(() -> QueryBuilder.collection(TestClass.class).whereGreaterThan(NO_ATTRIBUTE, "x"));
        assertClear(() -> QueryBuilder.collection(TestClass.class).whereIn(NO_ATTRIBUTE, java.util.List.of("x")));
        assertClear(() -> QueryBuilder.collection(TestClass.class).select(NO_ATTRIBUTE));
        assertClear(() -> QueryBuilder.withKey(NO_ATTRIBUTE, "x"));
    }

    @Test
    void aggregationsAndServiceCallsRejectNull() {
        final Attribute<TestClass, Number> noNumber = null;

        assertClear(() -> Aggregation.sum(noNumber));
        assertClear(() -> Aggregation.average(noNumber));
        assertClear(() -> PersistenceServiceFactory.create(null).set(new TestClass(), NO_ATTRIBUTE));
    }

    /** Holds a filled attribute, so the test can reach the second argument of the builders. */
    private static final class TestClass_Holder {
        static final Attribute<TestClass, String> ID = Attributes.attribute(TestClass.class, "testId");
    }
}
