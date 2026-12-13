package io.github.bgizdov.firestore.mapper.provider.firestore.query;

import static io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder.collection;
import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.bgizdov.firestore.mapper.entity.TestChildClass;
import io.github.bgizdov.firestore.mapper.entity.TestClass;
import io.github.bgizdov.firestore.mapper.entity.TestClass_;
import io.github.bgizdov.firestore.mapper.entity.TestGrandChildClass;
import io.github.bgizdov.firestore.mapper.entity.TestItemClass;
import io.github.bgizdov.firestore.mapper.entity.TestItemClass_;
import io.github.bgizdov.firestore.mapper.entity.TestSubItemClass;
import io.github.bgizdov.firestore.mapper.metadata.AttributeValue;
import io.github.bgizdov.firestore.mapper.metadata.MetadataProcessor;
import io.github.bgizdov.firestore.mapper.provider.firestore.EntityHelper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

/**
 * Reads built with subCollection must look at the path writes use. A parent named by class
 * ({@code @Parent(X.class)}) is written with the collection prefix, like the entity's own
 * collection; a parent named by a literal collection is written exactly as given.
 */
class QueryBuilderTest {

    @BeforeEach
    void setUp() {
        MetadataProcessor.init("io.github.bgizdov.firestore.mapper.entity");
        EntityHelper.INSTANCE.setCollectionNamePrefix("pre_");
    }

    @AfterEach
    void tearDown() {
        EntityHelper.INSTANCE.setCollectionNamePrefix("");
    }

    @Test
    void topLevelCollectionHasThePrefix() {
        assertEquals("pre_test", collection(TestClass.class).getPath());
    }

    @Test
    void literalParentSubCollectionReadsTheWrittenPath() {
        final QueryBuilder<TestChildClass> query =
            collection(TestClass.class).withId("t1").subCollection(TestChildClass.class);

        // TestChildClass declares @Parent(collection = "pre_test"): written at that literal path
        final TestChildClass child = new TestChildClass();
        child.setTestId("t1");
        assertEquals("pre_test/t1/pre_child", query.getPath());
        assertEquals(EntityHelper.INSTANCE.getCollectionPath(child), query.getPath());
    }

    @Test
    void classParentSubCollectionReadsTheWrittenPath() {
        final QueryBuilder<TestItemClass> query =
            collection(TestClass.class).withId("t1").subCollection(TestItemClass.class);

        final TestItemClass item = new TestItemClass();
        item.setTestId("t1");
        assertEquals("pre_test/t1/pre_item", query.getPath());
        assertEquals(EntityHelper.INSTANCE.getCollectionPath(item), query.getPath());
    }

    @Test
    void documentInSubCollection() {
        assertEquals("pre_test/t1/pre_child/c1", collection(TestClass.class).withId("t1")
            .subCollection(TestChildClass.class).withId("c1").getPath());
        assertEquals("pre_test/t1/pre_item/i1", collection(TestClass.class).withId("t1")
            .subCollection(TestItemClass.class).withId("i1").getPath());
    }

    @Test
    void deeperClassParentsArePrefixedAtEveryLevel() {
        final QueryBuilder<TestSubItemClass> query = collection(TestClass.class).withId("t1")
            .subCollection(TestItemClass.class).withId("i1").subCollection(TestSubItemClass.class);

        final TestSubItemClass sub = new TestSubItemClass();
        sub.setTestId("t1");
        sub.setItemId("i1");
        assertEquals("pre_test/t1/pre_item/i1/pre_sub", query.getPath());
        assertEquals(EntityHelper.INSTANCE.getCollectionPath(sub), query.getPath());
    }

    @Test
    void classParentUnderLiteralParentPrefixesTheClassSegment() {
        final QueryBuilder<TestGrandChildClass> query = collection(TestClass.class).withId("t1")
            .subCollection(TestChildClass.class).withId("c1").subCollection(TestGrandChildClass.class);

        // the literal segment is written as given; the class segment (child) is prefixed
        final TestGrandChildClass grandChild = new TestGrandChildClass();
        grandChild.setTestId("t1");
        grandChild.setChildId("c1");
        assertEquals("pre_test/t1/pre_child/c1/pre_grandchild", query.getPath());
        assertEquals(EntityHelper.INSTANCE.getCollectionPath(grandChild), query.getPath());
    }

    @Test
    void childWithoutParentKeepsTheQueriedPath() {
        assertEquals("pre_test/t1/pre_test", collection(TestClass.class).withId("t1")
            .subCollection(TestClass.class).getPath());
    }

    @Test
    void subCollectionAfterWithKey() {
        assertEquals("pre_test/t1/pre_child", QueryBuilder.withKey(TestClass_.testId, "t1")
            .subCollection(TestChildClass.class).getPath());
        assertEquals("pre_test/t1/pre_item", QueryBuilder.withKey(TestClass_.testId, "t1")
            .subCollection(TestItemClass.class).getPath());
    }

    @Test
    void withKeysOfAClassParentChildUsesThePrefixedPath() {
        final QueryBuilder<TestItemClass> query = QueryBuilder.withKeys(Arrays.asList(
            AttributeValue.of(TestItemClass_.testId, "t1"), AttributeValue.of(TestItemClass_.id, "i1")));

        assertEquals("pre_test/t1/pre_item/i1", query.getPath());
        assertEquals("pre_test/t1/pre_item/i1/pre_sub", query.subCollection(TestSubItemClass.class).getPath());
    }

    @Test
    void subCollectionOfAnExplicitPath() {
        assertEquals("custom/pre_child",
            collection("custom", TestClass.class).subCollection(TestChildClass.class).getPath());
    }

    @Test
    void withoutPrefixNothingChanges() {
        EntityHelper.INSTANCE.setCollectionNamePrefix("");

        assertEquals("test/t1/child", collection(TestClass.class).withId("t1")
            .subCollection(TestChildClass.class).getPath());
        assertEquals("test/t1/item", collection(TestClass.class).withId("t1")
            .subCollection(TestItemClass.class).getPath());
    }
}
