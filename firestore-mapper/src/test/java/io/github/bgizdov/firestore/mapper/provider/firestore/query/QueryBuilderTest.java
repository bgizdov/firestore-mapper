package io.github.bgizdov.firestore.mapper.provider.firestore.query;

import static io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder.collection;
import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.bgizdov.firestore.mapper.entity.Entity;
import io.github.bgizdov.firestore.mapper.entity.EntityDeclarationException;
import io.github.bgizdov.firestore.mapper.entity.TestChildClass;
import io.github.bgizdov.firestore.mapper.entity.TestClass;
import io.github.bgizdov.firestore.mapper.entity.TestClass_;
import io.github.bgizdov.firestore.mapper.entity.TestGrandChildClass;
import io.github.bgizdov.firestore.mapper.entity.TestItemClass;
import io.github.bgizdov.firestore.mapper.entity.TestItemClass_;
import io.github.bgizdov.firestore.mapper.entity.TestSubItemClass;
import io.github.bgizdov.firestore.mapper.entity.TestSubItemClass_;
import io.github.bgizdov.firestore.mapper.exception.PersistenceException;
import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.AttributeValue;
import io.github.bgizdov.firestore.mapper.metadata.Attributes;
import io.github.bgizdov.firestore.mapper.provider.firestore.EntityHelper;
import io.github.bgizdov.firestore.mapper.provider.firestore.EntityHelperImpl;
import io.github.bgizdov.firestore.mapper.provider.firestore.PersistenceConfig;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Reads built with subCollection must look at the path writes use. A parent named by class
 * ({@code @Parent(X.class)}) is written with the collection prefix, like the entity's own
 * collection; a parent named by a literal collection is written exactly as given.
 */
class QueryBuilderTest {

    private static final PersistenceConfig PREFIXED = PersistenceConfig.builder().collectionPrefix("pre_").build();
    private static final PersistenceConfig PLAIN = PersistenceConfig.builder().build();
    private static final EntityHelper HELPER = new EntityHelperImpl(PREFIXED);

    @Test
    void topLevelCollectionHasThePrefix() {
        assertEquals("pre_test", collection(TestClass.class).resolvePath(PREFIXED));
    }

    @Test
    void literalParentSubCollectionReadsTheWrittenPath() {
        final QueryBuilder<TestChildClass> query =
            collection(TestClass.class).withId("t1").subCollection(TestChildClass.class);

        // TestChildClass declares @Parent(collection = "pre_test"): written at that literal path
        final TestChildClass child = new TestChildClass();
        child.setTestId("t1");
        assertEquals("pre_test/t1/pre_child", query.resolvePath(PREFIXED));
        assertEquals(HELPER.getCollectionPath(child), query.resolvePath(PREFIXED));
    }

    @Test
    void classParentSubCollectionReadsTheWrittenPath() {
        final QueryBuilder<TestItemClass> query =
            collection(TestClass.class).withId("t1").subCollection(TestItemClass.class);

        final TestItemClass item = new TestItemClass();
        item.setTestId("t1");
        assertEquals("pre_test/t1/pre_item", query.resolvePath(PREFIXED));
        assertEquals(HELPER.getCollectionPath(item), query.resolvePath(PREFIXED));
    }

    @Test
    void documentInSubCollection() {
        assertEquals("pre_test/t1/pre_child/c1", collection(TestClass.class).withId("t1")
            .subCollection(TestChildClass.class).withId("c1").resolvePath(PREFIXED));
        assertEquals("pre_test/t1/pre_item/i1", collection(TestClass.class).withId("t1")
            .subCollection(TestItemClass.class).withId("i1").resolvePath(PREFIXED));
    }

    @Test
    void deeperClassParentsArePrefixedAtEveryLevel() {
        final QueryBuilder<TestSubItemClass> query = collection(TestClass.class).withId("t1")
            .subCollection(TestItemClass.class).withId("i1").subCollection(TestSubItemClass.class);

        final TestSubItemClass sub = new TestSubItemClass();
        sub.setTestId("t1");
        sub.setItemId("i1");
        assertEquals("pre_test/t1/pre_item/i1/pre_sub", query.resolvePath(PREFIXED));
        assertEquals(HELPER.getCollectionPath(sub), query.resolvePath(PREFIXED));
    }

    @Test
    void classParentUnderLiteralParentPrefixesTheClassSegment() {
        final QueryBuilder<TestGrandChildClass> query = collection(TestClass.class).withId("t1")
            .subCollection(TestChildClass.class).withId("c1").subCollection(TestGrandChildClass.class);

        // the literal segment is written as given; the class segment (child) is prefixed
        final TestGrandChildClass grandChild = new TestGrandChildClass();
        grandChild.setTestId("t1");
        grandChild.setChildId("c1");
        assertEquals("pre_test/t1/pre_child/c1/pre_grandchild", query.resolvePath(PREFIXED));
        assertEquals(HELPER.getCollectionPath(grandChild), query.resolvePath(PREFIXED));
    }

    @Test
    void childWithoutParentKeepsTheQueriedPath() {
        assertEquals("pre_test/t1/pre_test", collection(TestClass.class).withId("t1")
            .subCollection(TestClass.class).resolvePath(PREFIXED));
    }

    @Test
    void subCollectionAfterWithKey() {
        assertEquals("pre_test/t1/pre_child", QueryBuilder.withKey(TestClass_.testId, "t1")
            .subCollection(TestChildClass.class).resolvePath(PREFIXED));
        assertEquals("pre_test/t1/pre_item", QueryBuilder.withKey(TestClass_.testId, "t1")
            .subCollection(TestItemClass.class).resolvePath(PREFIXED));
    }

    @Test
    void withKeysOfAClassParentChildUsesThePrefixedPath() {
        final QueryBuilder<TestItemClass> query = QueryBuilder.withKeys(Arrays.asList(
            AttributeValue.of(TestItemClass_.testId, "t1"), AttributeValue.of(TestItemClass_.id, "i1")));

        assertEquals("pre_test/t1/pre_item/i1", query.resolvePath(PREFIXED));
        assertEquals("pre_test/t1/pre_item/i1/pre_sub", query.subCollection(TestSubItemClass.class).resolvePath(PREFIXED));
    }

    @Test
    void subCollectionOfAnExplicitPath() {
        assertEquals("custom/pre_child",
            collection("custom", TestClass.class).subCollection(TestChildClass.class).resolvePath(PREFIXED));
    }

    @Test
    void withoutPrefixNothingChanges() {
        assertEquals("test/t1/child", collection(TestClass.class).withId("t1")
            .subCollection(TestChildClass.class).resolvePath(PLAIN));
        assertEquals("test/t1/item", collection(TestClass.class).withId("t1")
            .subCollection(TestItemClass.class).resolvePath(PLAIN));
    }

    /** A query holds no settings: the service that runs it resolves the path with its own prefix. */
    @Test
    void oneQueryResolvesUnderEachConfig() {
        final QueryBuilder<TestSubItemClass> query = collection(TestClass.class).withId("t1")
            .subCollection(TestItemClass.class).withId("i1").subCollection(TestSubItemClass.class);
        final QueryBuilder<TestItemClass> byKeys = QueryBuilder.withKeys(Arrays.asList(
            AttributeValue.of(TestItemClass_.testId, "t1"), AttributeValue.of(TestItemClass_.id, "i1")));
        final PersistenceConfig other = PersistenceConfig.builder().collectionPrefix("fu_").build();

        assertEquals("pre_test/t1/pre_item/i1/pre_sub", query.resolvePath(PREFIXED));
        assertEquals("test/t1/item/i1/sub", query.resolvePath(PLAIN));
        assertEquals("fu_test/t1/fu_item/i1/fu_sub", query.resolvePath(other));
        assertEquals("pre_test/t1/pre_item/i1", byKeys.resolvePath(PREFIXED));
        assertEquals("test/t1/item/i1", byKeys.resolvePath(PLAIN));
        assertEquals("fu_test/t1/fu_item/i1/fu_sub", byKeys.subCollection(TestSubItemClass.class).resolvePath(other));
        assertEquals("pre_test/t1/pre_item/i1/x", byKeys.withPath("/x").resolvePath(PREFIXED));
        assertEquals("test/t1/item/i1", byKeys.resultType(Object.class).resolvePath(PLAIN));
    }

    @Test
    void resolvingNeedsAConfig() {
        assertThatThrownBy(() -> collection(TestClass.class).resolvePath(null))
            .isInstanceOf(NullPointerException.class).hasMessage("config");
    }

    @Test
    void withKeysRejectsNoKeys() {
        assertThatThrownBy(() -> QueryBuilder.withKeys(null))
            .isExactlyInstanceOf(IllegalArgumentException.class).hasMessage("key Attriutes are required");
        assertThatThrownBy(() -> QueryBuilder.withKeys(Collections.emptyList()))
            .isExactlyInstanceOf(IllegalArgumentException.class).hasMessage("key Attriutes are required");
    }

    @Test
    void withKeysRejectsADuplicateAttributeName() {
        assertThatThrownBy(() -> QueryBuilder.withKeys(Arrays.asList(
                AttributeValue.of(TestClass_.testId, "t1"), AttributeValue.of(TestClass_.testId, "t2"))))
            .isExactlyInstanceOf(IllegalArgumentException.class).hasMessageContaining("testId");
    }

    @Test
    void withKeysRejectsAMissingIdWhenCalled() {
        assertThatThrownBy(() -> QueryBuilder.withKeys(Arrays.asList(
                AttributeValue.of(TestSubItemClass_.itemId, "i1"), AttributeValue.of(TestSubItemClass_.testId, "t1"))))
            .isExactlyInstanceOf(PersistenceException.class)
            .cause().isExactlyInstanceOf(NullPointerException.class).hasMessage("Id/IdReferences are required: id");
        assertThatThrownBy(() -> QueryBuilder.withKey(TestClass_.testId, null))
            .isExactlyInstanceOf(PersistenceException.class)
            .cause().hasMessage("Id/IdReferences are required: testId");
    }

    @Test
    void withKeysRejectsAMissingIdReferenceWhenCalled() {
        assertThatThrownBy(() -> QueryBuilder.withKeys(Arrays.asList(
                AttributeValue.of(TestSubItemClass_.itemId, "i1"), AttributeValue.of(TestSubItemClass_.id, "s1"))))
            .isExactlyInstanceOf(PersistenceException.class)
            .cause().isExactlyInstanceOf(NullPointerException.class).hasMessage("Id/IdReferences are required: testId");
    }

    @Test
    void withKeysRejectsAMissingParentIdWhenCalled() {
        assertThatThrownBy(() -> QueryBuilder.withKeys(Arrays.asList(
                AttributeValue.of(TestSubItemClass_.testId, "t1"), AttributeValue.of(TestSubItemClass_.id, "s1"))))
            .isExactlyInstanceOf(NullPointerException.class)
            .hasMessage("parent id cannot be null: itemId");
        assertThatThrownBy(() -> QueryBuilder.withKeys(Arrays.asList(
                AttributeValue.of(TestItemClass_.testId, null), AttributeValue.of(TestItemClass_.id, "i1"))))
            .isExactlyInstanceOf(NullPointerException.class)
            .hasMessage("parent id cannot be null: testId");
    }

    /** An entity without an {@code @Id} has no document to name by keys; that fails at the call, not when run. */
    @Test
    void withKeysRejectsAnEntityWithoutAnIdWhenCalled() {
        final Attribute<NoIdEntity, String> name = Attributes.attribute(NoIdEntity.class, "name");

        assertThatThrownBy(() -> QueryBuilder.withKey(name, "n1"))
            .isExactlyInstanceOf(EntityDeclarationException.class)
            .hasMessage("@Id not found for class: " + NoIdEntity.class);
    }

    @Entity("no_id")
    public static class NoIdEntity {
        private String name;
    }

    @Test
    void withKeysKeepsItsOwnCopyOfTheKeys() {
        final List<AttributeValue<TestItemClass, ?>> keys = new ArrayList<>(Arrays.asList(
            AttributeValue.of(TestItemClass_.testId, "t1"), AttributeValue.of(TestItemClass_.id, "i1")));
        final QueryBuilder<TestItemClass> query = QueryBuilder.withKeys(keys);

        keys.set(1, AttributeValue.of(TestItemClass_.id, "other"));

        assertThat(query.resolvePath(PLAIN)).isEqualTo("test/t1/item/i1");
        assertThat(query.getResultType()).isEqualTo(TestItemClass.class);
        assertThat(query.isCollectionGroup()).isFalse();
    }
}
