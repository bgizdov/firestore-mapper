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
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

class EntityHelperImplTest {

    private static final EntityHelper HELPER = new EntityHelperImpl(PersistenceConfig.builder().build());


    @Test
    void shouldThrowIdValuesArePresent() {
        final EntityObject testObj = new EntityObject();
        Assertions.assertThrows(PersistenceException.class, () -> HELPER.validateIdsNotNull(testObj));
        testObj.setId(RandomStringUtils.randomAlphanumeric(5));
        Assertions.assertThrows(PersistenceException.class, () -> HELPER.validateIdsNotNull(testObj));
        testObj.setParentId(RandomStringUtils.randomAlphanumeric(5));
        Assertions.assertThrows(PersistenceException.class, () -> HELPER.validateIdsNotNull(testObj));
        testObj.setSuperParentId(RandomStringUtils.randomAlphanumeric(5));
        Assertions.assertDoesNotThrow(() -> HELPER.validateIdsNotNull(testObj));
    }

    @Test
    void shouldGetDocumentPathForSimpleEntity() {
        final EntitySuperParent parent = new EntitySuperParent();
        parent.setId(RandomStringUtils.randomAlphanumeric(2));
        parent.setName(RandomStringUtils.randomAlphanumeric(3));

        final String documentPath = HELPER.getDocumentPath(parent);

        Assertions.assertEquals("super/" + parent.getId(), documentPath);
    }

    @Test
    void shouldGetDocumentPathForHierarchyEntity() {
        final EntityObject object = new EntityObject();
       object.setId(RandomStringUtils.randomAlphanumeric(4));
       object.setParentId(RandomStringUtils.randomAlphanumeric(4));
       object.setSuperParentId(RandomStringUtils.randomAlphanumeric(4));
       object.setValue(RandomStringUtils.randomAlphanumeric(4));

        final String documentPath = HELPER.getDocumentPath(object);

        Assertions.assertEquals("super/" + object.getSuperParentId() + "/parent/" + object.getParentId() + "/obj/" + object.getId(),  documentPath);
    }

    @Test
    void shouldGetDocumentPathForHierarchyEntityCollectionReference() {
        final EntityParentCollectionReference object = new EntityParentCollectionReference();
       object.setId(RandomStringUtils.randomAlphanumeric(4));
       object.setParentId(RandomStringUtils.randomAlphanumeric(4));
       object.setName(RandomStringUtils.randomAlphanumeric(4));

        final String documentPath = HELPER.getDocumentPath(object);

        Assertions.assertEquals("parent-ref/" + object.getParentId() + "/child/" + object.getId(),  documentPath);
    }

    @Test
    void shouldthrowExceptionIfCollectionReferenceIsEmpty() {
        final EmptyParentCollectionReference object = new EmptyParentCollectionReference();
       object.setId(RandomStringUtils.randomAlphanumeric(4));
       object.setParentId(RandomStringUtils.randomAlphanumeric(4));
       object.setName(RandomStringUtils.randomAlphanumeric(4));

       Assertions.assertThrows(EntityDeclarationException.class, () -> HELPER.getDocumentPath(object));
    }



    @Test
    void shouldGetCollectionForHierarchyEntity() {
        final EntityObject object = new EntityObject();
       object.setId(RandomStringUtils.randomAlphanumeric(4));
       object.setParentId(RandomStringUtils.randomAlphanumeric(4));
       object.setSuperParentId(RandomStringUtils.randomAlphanumeric(4));
       object.setValue(RandomStringUtils.randomAlphanumeric(4));

        final String collectionPath = HELPER.getCollectionPath(object);

        Assertions.assertEquals("super/" + object.getSuperParentId() + "/parent/" + object.getParentId() + "/obj" ,  collectionPath);
    }

    @Test
    void shouldSetTheIdOfEntity() {
        final String id = RandomStringUtils.randomAlphanumeric(4);
        final EntityObject object = new EntityObject();

        HELPER.setId(object, id);

        Assertions.assertEquals(id, object.getId());
    }

    @Test
    void shouldGetTheIdOfEntity() {
        final EntityObject object = new EntityObject();
        object.setId(RandomStringUtils.randomAlphanumeric(5));

        final String id = HELPER.getId(object);

        Assertions.assertEquals(id, object.getId());
    }

    @Test
    void shouldSetCreateTimeForEntity() {
        final EntitySuperParent object = new EntitySuperParent();

        Assertions.assertNull(object.getCreated());

        HELPER.setCreateTime(object);

        Assertions.assertNotNull(object.getCreated());
    }

    @Test
    void shouldSetUpdateTimeForEntity() {
        final EntitySuperParent object = new EntitySuperParent();

        Assertions.assertNull(object.getUpdateTime());

        HELPER.setUpdateTime(object);

        Assertions.assertNotNull(object.getUpdateTime());
    }

    @Test
    void shouldThrowExceptionWhenIdFieldsAreMissing() {
        final EntityObject entityObject = new EntityObject();

        Assertions.assertThrows(PersistenceException.class, () ->HELPER.validateIdsNotNull(entityObject));
        entityObject.setId(RandomStringUtils.randomAlphanumeric(4));
        Assertions.assertThrows(PersistenceException.class, () ->HELPER.validateIdsNotNull(entityObject));
        entityObject.setParentId(RandomStringUtils.randomAlphanumeric(4));
        Assertions.assertThrows(PersistenceException.class, () ->HELPER.validateIdsNotNull(entityObject));
        entityObject.setSuperParentId(RandomStringUtils.randomAlphanumeric(4));
        Assertions.assertDoesNotThrow(() ->HELPER.validateIdsNotNull(entityObject));
    }

    // Pins current 1.6.x behaviour that differs from the original documentation (bare @Parent + @IdReference).
    @Test
    void bareParentWithIdReferenceIsRejected() {
        final BareParentWithIdReference object = new BareParentWithIdReference();
        object.setId("1");
        object.setParentId("2");

        assertThatThrownBy(() -> HELPER.getDocumentPath(object))
                .isExactlyInstanceOf(EntityDeclarationException.class)
                .hasMessageContaining("Parent is missing either value/collection");
    }

    @Test
    void parentAndIdReferenceWithSameClassOnOneFieldCountsOnce() {
        final ParentAndIdReferenceSameClass object = new ParentAndIdReferenceSameClass();
        object.setId("1");
        object.setParentId("2");

        assertThat(HELPER.getDocumentPath(object)).isEqualTo("super/2/dup/1");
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
        final String mappedCollection = HELPER.getMappedCollection(EntityObject.class);
        Assertions.assertEquals("obj", mappedCollection);
    }


    @Test
    void missingParentIdOnTheEntityNamesTheField() {
        final EntityParent object = new EntityParent();
        object.setId("1");

        assertThatThrownBy(() -> HELPER.getDocumentPath(object))
                .isExactlyInstanceOf(NullPointerException.class)
                .hasMessage("parent id cannot be null: parentId");
    }

    @Test
    void missingParentIdInTheKeysNamesTheField() {
        final var keys = SetAttribute.Helper.getKeys(SetAttribute.withKeys(TestChildClass_.id, "c1"));

        assertThatThrownBy(() -> HELPER.getDocumentPath(keys))
                .isExactlyInstanceOf(NullPointerException.class)
                .hasMessage("parent id cannot be null: testId");
    }

    @Test
    void setVersionConvertsToInstant() {
        final Account account = new Account();
        final Timestamp version = Timestamp.ofTimeSecondsAndNanos(1_700_000_000L, 123_000_000);

        HELPER.setVersion(account, version);

        assertThat(account.getVersion()).isEqualTo(Instant.ofEpochSecond(1_700_000_000L, 123_000_000));
        assertThat(HELPER.getVersion(account)).contains(version);
    }

    @Test
    void setVersionKeepsTimestamp() {
        final VersionedWithTimestamp entity = new VersionedWithTimestamp();
        final Timestamp version = Timestamp.ofTimeSecondsAndNanos(5, 6);

        HELPER.setVersion(entity, version);

        assertThat(entity.getVersion()).isEqualTo(version);
        assertThat(HELPER.getVersion(entity)).contains(version);
    }

    @Test
    void getVersionEmptyWhenNull() {
        assertThat(HELPER.getVersion(new Account())).isEmpty();
        assertThat(HELPER.getVersion(new EntityObject())).isEmpty();
    }

    @Test
    void setVersionOnUnversionedEntityIsIgnored() {
        final EntityObject entity = new EntityObject();
        HELPER.setVersion(entity, Timestamp.now());
        assertThat(entity.getValue()).isNull();
    }

    @Test
    void isVersioned() {
        assertThat(HELPER.isVersioned(Account.class)).isTrue();
        assertThat(HELPER.isVersioned(EntityObject.class)).isFalse();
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
        assertThat(HELPER.getCreateTime(new LocalDateTimeStamped())).isEmpty();
    }

    @Test
    void getCreateTimeConvertsLocalDateTimeCreateTime() {
        final LocalDateTimeStamped entity = new LocalDateTimeStamped();
        entity.setCreated(LocalDateTime.of(2020, 3, 15, 13, 45, 59));

        assertThat(HELPER.getCreateTime(entity))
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

    @Entity("rec")
    record RecordEntity(@Id String id, @Parent(EntityParent.class) String parentId,
                        @IdReference(EntitySuperParent.class) String superParentId, String name,
                        @CreateTime LocalDateTime created, @UpdateTime Date updated, @Version Instant version) {
    }

    private static RecordEntity recordEntity() {
        return new RecordEntity("r1", "p1", "s1", "n", LocalDateTime.of(2020, 3, 15, 13, 45, 59), new Date(5L),
                Instant.ofEpochSecond(3));
    }

    @Test
    void aRecordIsReadLikeAClass() {
        final RecordEntity entity = recordEntity();

        assertThat(HELPER.getId(entity)).isEqualTo("r1");
        assertThat(HELPER.getDocumentPath(entity)).isEqualTo("super/s1/parent/p1/rec/r1");
        assertThat(HELPER.getCreateTime(entity))
            .contains(Date.from(LocalDateTime.of(2020, 3, 15, 13, 45, 59).toInstant(ZoneOffset.UTC)));
        assertThat(HELPER.getVersion(entity)).contains(Timestamp.ofTimeSecondsAndNanos(3, 0));
        assertThat(HELPER.isVersioned(RecordEntity.class)).isTrue();
        assertThat(HELPER.getAllRequiredIdFields(RecordEntity.class)).containsExactlyInAnyOrder("id", "superParentId");
        Assertions.assertDoesNotThrow(() -> HELPER.validateIdsNotNull(entity));
    }

    @Test
    void theMutatorsRejectARecord() {
        final RecordEntity entity = recordEntity();
        final List<Runnable> mutators = List.of(
                () -> HELPER.setId(entity, "r2"),
                () -> HELPER.setCreateTime(entity),
                () -> HELPER.setCreateTime(entity, new Date()),
                () -> HELPER.setUpdateTime(entity),
                () -> HELPER.setUpdateTime(entity, new Date()),
                () -> HELPER.setVersion(entity, Timestamp.now()));

        for (final Runnable mutator : mutators) {
            assertThatThrownBy(mutator::run)
                    .isExactlyInstanceOf(UnsupportedOperationException.class)
                    .hasMessage("record entities are immutable");
        }
        assertThat(entity).isEqualTo(recordEntity());
    }
}
