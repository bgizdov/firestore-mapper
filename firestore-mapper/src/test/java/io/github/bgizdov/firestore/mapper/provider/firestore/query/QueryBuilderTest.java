package io.github.bgizdov.firestore.mapper.provider.firestore.query;

import static io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder.collection;
import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.bgizdov.firestore.mapper.entity.TestChildClass;
import io.github.bgizdov.firestore.mapper.entity.TestClass;
import io.github.bgizdov.firestore.mapper.entity.TestClass_;
import io.github.bgizdov.firestore.mapper.metadata.MetadataProcessor;
import io.github.bgizdov.firestore.mapper.provider.firestore.EntityHelper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Writes put the unprefixed parent path in front of the prefixed child collection. Reads built
 * with subCollection must look at the same path.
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
    void subCollectionReadsTheWrittenPath() {
        final QueryBuilder<TestChildClass> query =
            collection(TestClass.class).withId("t1").subCollection(TestChildClass.class);

        assertEquals("test/t1/pre_child", query.getPath());
        // not compared with getCollectionPath(child): TestChildClass names its parent collection
        // literally ("pre_test"); NamingAndPrefixIT checks the read path against a real write
    }

    @Test
    void documentInSubCollection() {
        assertEquals("test/t1/pre_child/c1", collection(TestClass.class).withId("t1")
            .subCollection(TestChildClass.class).withId("c1").getPath());
    }

    @Test
    void deeperLevelsKeepEarlierSegmentsUnprefixed() {
        assertEquals("test/t1/child/c1/pre_test", collection(TestClass.class).withId("t1")
            .subCollection(TestChildClass.class).withId("c1").subCollection(TestClass.class).getPath());
    }

    @Test
    void subCollectionAfterWithKey() {
        assertEquals("test/t1/pre_child", QueryBuilder.withKey(TestClass_.testId, "t1")
            .subCollection(TestChildClass.class).getPath());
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
    }
}
