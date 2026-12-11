package io.github.bgizdov.firestore.mapper.provider.firestore;

import com.google.common.collect.Sets;
import io.github.bgizdov.firestore.mapper.entity.CreateTime;
import io.github.bgizdov.firestore.mapper.entity.Entity;
import io.github.bgizdov.firestore.mapper.entity.EntityDeclarationException;
import io.github.bgizdov.firestore.mapper.entity.Id;
import io.github.bgizdov.firestore.mapper.entity.IdReference;
import io.github.bgizdov.firestore.mapper.entity.Parent;
import io.github.bgizdov.firestore.mapper.entity.UpdateTime;
import io.github.bgizdov.firestore.mapper.entity.Version;
import io.github.bgizdov.firestore.mapper.it.entity.Account;
import com.google.cloud.Timestamp;
import java.time.Instant;
import io.github.bgizdov.firestore.mapper.entity.TestChildClass_;
import io.github.bgizdov.firestore.mapper.exception.PersistenceException;
import io.github.bgizdov.firestore.mapper.metadata.MetadataProcessor;
import io.github.bgizdov.firestore.mapper.metadata.SetAttribute;
import lombok.Data;
import org.apache.commons.lang3.RandomStringUtils;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.lang.reflect.Field;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.Set;
import java.util.stream.Collectors;

class EntityHelperImplTest {


    @Test
    void shouldThrowIdValuesArePresent() {
        final EntityObject testObj = new EntityObject();
        Assertions.assertThrows(PersistenceException.class, () -> EntityHelper.INSTANCE.validateIdsNotNull(testObj));
        testObj.setId(RandomStringUtils.randomAlphanumeric(5));
        Assertions.assertThrows(PersistenceException.class, () -> EntityHelper.INSTANCE.validateIdsNotNull(testObj));
        testObj.setParentId(RandomStringUtils.randomAlphanumeric(5));
        Assertions.assertThrows(PersistenceException.class, () -> EntityHelper.INSTANCE.validateIdsNotNull(testObj));
        testObj.setSuperParentId(RandomStringUtils.randomAlphanumeric(5));
        Assertions.assertDoesNotThrow(() -> EntityHelper.INSTANCE.validateIdsNotNull(testObj));
    }

    @Test
    void shouldGetDocumentPathForSimpleEntity() {
        final EntitySuperParent parent = new EntitySuperParent();
        parent.setId(RandomStringUtils.randomAlphanumeric(2));
        parent.setName(RandomStringUtils.randomAlphanumeric(3));

        final String documentPath = EntityHelper.INSTANCE.getDocumentPath(parent);

        Assertions.assertEquals("super/" + parent.getId(), documentPath);
    }

    @Test
    void shouldGetDocumentPathForHierarchyEntity() {
        final EntityObject object = new EntityObject();
       object.setId(RandomStringUtils.randomAlphanumeric(4));
       object.setParentId(RandomStringUtils.randomAlphanumeric(4));
       object.setSuperParentId(RandomStringUtils.randomAlphanumeric(4));
       object.setValue(RandomStringUtils.randomAlphanumeric(4));

        final String documentPath = EntityHelper.INSTANCE.getDocumentPath(object);

        Assertions.assertEquals("super/" + object.getSuperParentId() + "/parent/" + object.getParentId() + "/obj/" + object.getId(),  documentPath);
    }

    @Test
    void shouldGetDocumentPathForHierarchyEntityCollectionReference() {
        final EntityParentCollectionReference object = new EntityParentCollectionReference();
       object.setId(RandomStringUtils.randomAlphanumeric(4));
       object.setParentId(RandomStringUtils.randomAlphanumeric(4));
       object.setName(RandomStringUtils.randomAlphanumeric(4));

        final String documentPath = EntityHelper.INSTANCE.getDocumentPath(object);

        Assertions.assertEquals("parent-ref/" + object.getParentId() + "/child/" + object.getId(),  documentPath);
    }

    @Test
    void shouldthrowExceptionIfCollectionReferenceIsEmpty() {
        final EmptyParentCollectionReference object = new EmptyParentCollectionReference();
       object.setId(RandomStringUtils.randomAlphanumeric(4));
       object.setParentId(RandomStringUtils.randomAlphanumeric(4));
       object.setName(RandomStringUtils.randomAlphanumeric(4));

       Assertions.assertThrows(EntityDeclarationException.class, () -> EntityHelper.INSTANCE.getDocumentPath(object));
    }



    @Test
    void shouldGetCollectionForHierarchyEntity() {
        final EntityObject object = new EntityObject();
       object.setId(RandomStringUtils.randomAlphanumeric(4));
       object.setParentId(RandomStringUtils.randomAlphanumeric(4));
       object.setSuperParentId(RandomStringUtils.randomAlphanumeric(4));
       object.setValue(RandomStringUtils.randomAlphanumeric(4));

        final String collectionPath = EntityHelper.INSTANCE.getCollectionPath(object);

        Assertions.assertEquals("super/" + object.getSuperParentId() + "/parent/" + object.getParentId() + "/obj" ,  collectionPath);
    }

    @Test
    void shouldSetTheIdOfEntity() {
        final String id = RandomStringUtils.randomAlphanumeric(4);
        final EntityObject object = new EntityObject();

        EntityHelper.INSTANCE.setId(object, id);

        Assertions.assertEquals(id, object.getId());
    }

    @Test
    void shouldGetTheIdOfEntity() {
        final EntityObject object = new EntityObject();
        object.setId(RandomStringUtils.randomAlphanumeric(5));

        final String id = EntityHelper.INSTANCE.getId(object);

        Assertions.assertEquals(id, object.getId());
    }

    @Test
    void shouldSetCreateTimeForEntity() {
        final EntitySuperParent object = new EntitySuperParent();

        Assertions.assertNull(object.getCreated());

        EntityHelper.INSTANCE.setCreateTime(object);

        Assertions.assertNotNull(object.getCreated());
    }

    @Test
    void shouldSetUpdateTimeForEntity() {
        final EntitySuperParent object = new EntitySuperParent();

        Assertions.assertNull(object.getUpdateTime());

        EntityHelper.INSTANCE.setUpdateTime(object);

        Assertions.assertNotNull(object.getUpdateTime());
    }

    @Test
    void shouldThrowExceptionWhenIdFieldsAreMissing() {
        final EntityObject entityObject = new EntityObject();

        Assertions.assertThrows(PersistenceException.class, () ->EntityHelper.INSTANCE.validateIdsNotNull(entityObject));
        entityObject.setId(RandomStringUtils.randomAlphanumeric(4));
        Assertions.assertThrows(PersistenceException.class, () ->EntityHelper.INSTANCE.validateIdsNotNull(entityObject));
        entityObject.setParentId(RandomStringUtils.randomAlphanumeric(4));
        Assertions.assertThrows(PersistenceException.class, () ->EntityHelper.INSTANCE.validateIdsNotNull(entityObject));
        entityObject.setSuperParentId(RandomStringUtils.randomAlphanumeric(4));
        Assertions.assertDoesNotThrow(() ->EntityHelper.INSTANCE.validateIdsNotNull(entityObject));
    }

    // Pins current 1.6.x behaviour that differs from the original documentation (bare @Parent + @IdReference).
    @Test
    void bareParentWithIdReferenceIsRejected() {
        final BareParentWithIdReference object = new BareParentWithIdReference();
        object.setId("1");
        object.setParentId("2");

        assertThatThrownBy(() -> EntityHelper.INSTANCE.getDocumentPath(object))
                .isExactlyInstanceOf(EntityDeclarationException.class)
                .hasMessageContaining("Parent is missing either value/collection");
    }

    @Test
    void parentAndIdReferenceWithSameClassOnOneFieldCountsOnce() {
        final ParentAndIdReferenceSameClass object = new ParentAndIdReferenceSameClass();
        object.setId("1");
        object.setParentId("2");

        assertThat(EntityHelper.INSTANCE.getDocumentPath(object)).isEqualTo("super/2/dup/1");
    }

    @Test
    void shouldThrowExceptionWhenEntityNotFound() {
        Assertions.assertThrows(EntityDeclarationException.class, () -> EntityHelper.getEntity(Object.class));
    }

    @Test
    void shouldGetMappedEntity() {
        final Entity entity = EntityHelper.getEntity(EntityObject.class);
        Assertions.assertNotNull(entity);
        Assertions.assertEquals("obj", entity.value());
    }

    @Test
    void shouldGetMappedCollection() {
        final String mappedCollection = EntityHelper.INSTANCE.getMappedCollection(EntityObject.class);
        Assertions.assertEquals("obj", mappedCollection);
    }


    @Test
    void missingParentIdOnTheEntityNamesTheField() {
        final EntityParent object = new EntityParent();
        object.setId("1");

        assertThatThrownBy(() -> EntityHelper.INSTANCE.getDocumentPath(object))
                .isExactlyInstanceOf(NullPointerException.class)
                .hasMessage("parent id cannot be null: parentId");
    }

    @Test
    void missingParentIdInTheKeysNamesTheField() {
        MetadataProcessor.init("io.github.bgizdov.firestore.mapper.entity");
        final var keys = SetAttribute.Helper.getKeys(SetAttribute.withKeys(TestChildClass_.id, "c1"));

        assertThatThrownBy(() -> EntityHelper.INSTANCE.getDocumentPath(keys))
                .isExactlyInstanceOf(NullPointerException.class)
                .hasMessage("parent id cannot be null: testId");
    }

    @Test
    void setVersionConvertsToInstant() {
        final Account account = new Account();
        final Timestamp version = Timestamp.ofTimeSecondsAndNanos(1_700_000_000L, 123_000_000);

        EntityHelper.INSTANCE.setVersion(account, version);

        assertThat(account.getVersion()).isEqualTo(Instant.ofEpochSecond(1_700_000_000L, 123_000_000));
        assertThat(EntityHelper.INSTANCE.getVersion(account)).contains(version);
    }

    @Test
    void setVersionKeepsTimestamp() {
        final VersionedWithTimestamp entity = new VersionedWithTimestamp();
        final Timestamp version = Timestamp.ofTimeSecondsAndNanos(5, 6);

        EntityHelper.INSTANCE.setVersion(entity, version);

        assertThat(entity.getVersion()).isEqualTo(version);
        assertThat(EntityHelper.INSTANCE.getVersion(entity)).contains(version);
    }

    @Test
    void getVersionEmptyWhenNull() {
        assertThat(EntityHelper.INSTANCE.getVersion(new Account())).isEmpty();
        assertThat(EntityHelper.INSTANCE.getVersion(new EntityObject())).isEmpty();
    }

    @Test
    void setVersionOnUnversionedEntityIsIgnored() {
        final EntityObject entity = new EntityObject();
        EntityHelper.INSTANCE.setVersion(entity, Timestamp.now());
        assertThat(entity.getValue()).isNull();
    }

    @Test
    void isVersioned() {
        assertThat(EntityHelper.INSTANCE.isVersioned(Account.class)).isTrue();
        assertThat(EntityHelper.INSTANCE.isVersioned(EntityObject.class)).isFalse();
    }

    @Data
    @Entity("versioned")
    private static class VersionedWithTimestamp {
        @Id
        private String id;
        @Version
        private Timestamp version;
    }

    @Data
    @Entity("obj")
    private static class EntityObject {
        @Id
        private String id;
        @Parent(EntityParent.class)
        private String parentId;
        @IdReference(EntitySuperParent.class)
        private String superParentId;
        private String value;
    }

    @Data
    @Entity("parent")
    private static class EntityParent {
        @Id
        private String id;
        @Parent(EntitySuperParent.class)
        private String parentId;
        private String name;
    }

    @Data
    @Entity("super")
    private static class EntitySuperParent {
        @Id
        private String id;
        private String name;

        @CreateTime
        private Date created;

        @UpdateTime
        private Date updateTime;
    }

    @Data
    @Entity("child")
    private static class EntityParentCollectionReference {
        @Id
        private String id;
        @Parent(collection = "parent-ref")
        private String parentId;
        private String name;

        @CreateTime
        private Date created;

        @UpdateTime
        private Date updateTime;
    }

    @Data
    @Entity("child")
    private static class EmptyParentCollectionReference {
        @Id
        private String id;
        @Parent
        @IdReference
        private String parentId;
        private String name;

        @CreateTime
        private Date created;

        @UpdateTime
        private Date updateTime;
    }

    @Data
    @Entity("bare")
    private static class BareParentWithIdReference {
        @Id
        private String id;
        @Parent
        @IdReference(EntityParent.class)
        private String parentId;
    }

    @Data
    @Entity("dup")
    private static class ParentAndIdReferenceSameClass {
        @Id
        private String id;
        @Parent(EntitySuperParent.class)
        @IdReference(EntitySuperParent.class)
        private String parentId;
    }

    @Test
    void getCreateTimeIsEmptyWhenLocalDateTimeCreateTimeIsNull() {
        assertThat(EntityHelper.INSTANCE.getCreateTime(new LocalDateTimeStamped())).isEmpty();
    }

    @Test
    void getCreateTimeConvertsLocalDateTimeCreateTime() {
        final LocalDateTimeStamped entity = new LocalDateTimeStamped();
        entity.setCreated(LocalDateTime.of(2020, 3, 15, 13, 45, 59));

        assertThat(EntityHelper.INSTANCE.getCreateTime(entity))
            .contains(Date.from(LocalDateTime.of(2020, 3, 15, 13, 45, 59).toInstant(ZoneOffset.UTC)));
    }

    @Data
    @Entity("stamped")
    private static class LocalDateTimeStamped {
        @Id
        private String id;
        @CreateTime
        private LocalDateTime created;
    }
}
