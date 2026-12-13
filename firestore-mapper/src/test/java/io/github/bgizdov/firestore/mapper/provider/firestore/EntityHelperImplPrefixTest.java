package io.github.bgizdov.firestore.mapper.provider.firestore;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.bgizdov.firestore.mapper.entity.TestChildClass;
import io.github.bgizdov.firestore.mapper.entity.TestChildClass_;
import io.github.bgizdov.firestore.mapper.entity.TestClass;
import io.github.bgizdov.firestore.mapper.entity.TestClass_;
import io.github.bgizdov.firestore.mapper.entity.TestItemClass;
import io.github.bgizdov.firestore.mapper.entity.TestItemClass_;
import io.github.bgizdov.firestore.mapper.entity.TestSubItemClass;
import io.github.bgizdov.firestore.mapper.entity.TestSubItemClass_;
import io.github.bgizdov.firestore.mapper.metadata.AttributeValue;
import io.github.bgizdov.firestore.mapper.metadata.RemoveAttribute;
import io.github.bgizdov.firestore.mapper.metadata.SetAttribute;
import io.github.bgizdov.firestore.mapper.metadata.UpdateAttribute;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

/**
 * Attribute-keyed writes (SetAttribute, UpdateAttribute, RemoveAttribute) build their document
 * path from the key attributes. With a collection prefix it must match the path built from an
 * entity instance, or such writes land in an unprefixed collection.
 */
class EntityHelperImplPrefixTest {

    private final EntityHelper entityHelper =
            new EntityHelperImpl(PersistenceConfig.builder().collectionPrefix("pre_").build());

    @Test
    void keyPathOfATopLevelEntityHasThePrefix() {
        final SetAttribute<TestClass> set = SetAttribute.withKeys(TestClass_.testId, "t1")
                .set(TestClass_.testValue, "v");

        final String keyPath = entityHelper.getDocumentPath(SetAttribute.Helper.getKeys(set));

        final TestClass entity = new TestClass();
        entity.setTestId("t1");
        assertEquals("pre_test/t1", keyPath);
        assertEquals(entityHelper.getDocumentPath(entity), keyPath);
    }

    @Test
    void keyPathOfASubCollectionEntityMatchesTheEntityPath() {
        final TestChildClass entity = new TestChildClass();
        entity.setId("c1");
        entity.setTestId("t1");

        final String setPath = entityHelper.getDocumentPath(SetAttribute.Helper.getKeys(
                SetAttribute.withKeys(TestChildClass_.testId, "t1").withKey(TestChildClass_.id, "c1")));
        final String updatePath = entityHelper.getDocumentPath(UpdateAttribute.Helper.getKeys(
                UpdateAttribute.withKeys(TestChildClass_.testId, "t1").withKey(TestChildClass_.id, "c1")));
        final String removePath = entityHelper.getDocumentPath(RemoveAttribute.Helper.getKeys(
                RemoveAttribute.withKeys(TestChildClass_.testId, "t1").withKey(TestChildClass_.id, "c1")));

        assertEquals("pre_test/t1/pre_child/c1", entityHelper.getDocumentPath(entity));
        assertEquals(entityHelper.getDocumentPath(entity), setPath);
        assertEquals(entityHelper.getDocumentPath(entity), updatePath);
        assertEquals(entityHelper.getDocumentPath(entity), removePath);
    }

    @Test
    void classNamedParentsArePrefixedInTheEntityAndKeyPath() {
        final TestItemClass item = new TestItemClass();
        item.setId("i1");
        item.setTestId("t1");
        final TestSubItemClass sub = new TestSubItemClass();
        sub.setId("s1");
        sub.setItemId("i1");
        sub.setTestId("t1");

        final List<AttributeValue<TestItemClass, ?>> itemKeys = Arrays.asList(
                AttributeValue.of(TestItemClass_.testId, "t1"), AttributeValue.of(TestItemClass_.id, "i1"));
        final List<AttributeValue<TestSubItemClass, ?>> subKeys = Arrays.asList(
                AttributeValue.of(TestSubItemClass_.testId, "t1"), AttributeValue.of(TestSubItemClass_.itemId, "i1"),
                AttributeValue.of(TestSubItemClass_.id, "s1"));

        assertEquals("pre_test/t1/pre_item/i1", entityHelper.getDocumentPath(item));
        assertEquals("pre_test/t1/pre_item/i1", entityHelper.getDocumentPath(itemKeys));
        assertEquals("pre_test/t1/pre_item", entityHelper.getCollectionPath(item));
        assertEquals("pre_test/t1/pre_item", entityHelper.getCollectionPath(itemKeys));
        assertEquals("pre_test/t1/pre_item/i1/pre_sub/s1", entityHelper.getDocumentPath(sub));
        assertEquals("pre_test/t1/pre_item/i1/pre_sub/s1", entityHelper.getDocumentPath(subKeys));
    }

    @Test
    void withoutAPrefixPathsAreUnchanged() {
        final EntityHelper plain = new EntityHelperImpl(PersistenceConfig.builder().build());

        final String keyPath = plain.getDocumentPath(SetAttribute.Helper.getKeys(
                SetAttribute.withKeys(TestChildClass_.testId, "t1").withKey(TestChildClass_.id, "c1")));

        assertEquals("pre_test/t1/child/c1", keyPath);
    }

    /** Two helpers with different prefixes in one JVM build their own paths. */
    @Test
    void eachHelperUsesItsOwnPrefix() {
        final EntityHelper other = new EntityHelperImpl(PersistenceConfig.builder().collectionPrefix("fu_").build());
        final TestItemClass item = new TestItemClass();
        item.setId("i1");
        item.setTestId("t1");

        assertEquals("fu_test/t1/fu_item/i1", other.getDocumentPath(item));
        assertEquals("pre_test/t1/pre_item/i1", entityHelper.getDocumentPath(item));
        assertEquals("fu_item", other.getMappedCollection(TestItemClass.class));
        assertEquals("pre_item", entityHelper.getMappedCollection(TestItemClass.class));
    }

    @Test
    void aHelperNeedsAConfig() {
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> new EntityHelperImpl(null))
                .isInstanceOf(NullPointerException.class).hasMessage("config");
    }
}
