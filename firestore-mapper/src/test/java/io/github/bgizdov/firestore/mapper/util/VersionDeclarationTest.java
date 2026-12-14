package io.github.bgizdov.firestore.mapper.util;

import com.google.cloud.Timestamp;
import io.github.bgizdov.firestore.mapper.convert.Convert;
import io.github.bgizdov.firestore.mapper.entity.CreateTime;
import io.github.bgizdov.firestore.mapper.entity.Entity;
import io.github.bgizdov.firestore.mapper.entity.EntityDeclarationException;
import io.github.bgizdov.firestore.mapper.entity.Id;
import io.github.bgizdov.firestore.mapper.entity.UpdateTime;
import io.github.bgizdov.firestore.mapper.entity.Version;
import io.github.bgizdov.firestore.mapper.it.entity.Account;
import io.github.bgizdov.firestore.mapper.it.entity.MoneyConverter;
import lombok.Data;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Date;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VersionDeclarationTest {

    @Data
    @Entity("a")
    static class StringVersion {
        @Id
        private String id;
        @Version
        private String version;
    }

    @Data
    @Entity("a")
    static class TwoVersions {
        @Id
        private String id;
        @Version
        private Instant first;
        @Version
        private Instant second;
    }

    @Data
    @Entity("a")
    static class VersionWithUpdateTime {
        @Id
        private String id;
        @Version
        @UpdateTime
        private Instant stamp;
    }

    @Data
    @Entity("a")
    static class VersionWithCreateTime {
        @Id
        private String id;
        @Version
        @CreateTime
        private Instant stamp;
    }

    @Data
    @Entity("a")
    static class VersionWithId {
        @Id
        @Version
        private Instant id;
    }

    @Data
    @Entity("a")
    static class VersionWithConvert {
        @Id
        private String id;
        @Version
        @Convert(MoneyConverter.class)
        private Instant version;
    }

    @Data
    @Entity("a")
    static class TimestampVersion {
        @Id
        private String id;
        private String name;
        @Version
        private Timestamp version;
    }

    private static void assertRejected(Class<?> type, String field) {
        EntityDeclarationException e = assertThrows(EntityDeclarationException.class,
                () -> ClassMapper.getBeanMapper(type));
        assertTrue(e.getMessage().contains(type.getName()), e.getMessage());
        assertTrue(e.getMessage().contains(field), e.getMessage());
    }

    @Test
    void stringVersionRejected() {
        assertRejected(StringVersion.class, "version");
    }

    @Test
    void twoVersionsRejected() {
        assertRejected(TwoVersions.class, "second");
    }

    @Test
    void versionWithUpdateTimeOnSameFieldRejected() {
        assertRejected(VersionWithUpdateTime.class, "stamp");
        EntityDeclarationException e = assertThrows(EntityDeclarationException.class,
                () -> ClassMapper.getBeanMapper(VersionWithUpdateTime.class));
        assertTrue(e.getMessage().endsWith("cannot be combined with @UpdateTime"), e.getMessage());
    }

    @Test
    void versionWithCreateTimeOnSameFieldRejected() {
        assertRejected(VersionWithCreateTime.class, "stamp");
    }

    @Test
    void versionWithIdRejected() {
        assertRejected(VersionWithId.class, "id");
    }

    @Test
    void versionWithConvertRejected() {
        assertRejected(VersionWithConvert.class, "version");
    }

    @Test
    void versionNotSerialized() {
        Account account = new Account();
        account.setId("a1");
        account.setOwner("ann");
        account.setBalance(5L);
        account.setVersion(Instant.parse("2026-01-01T00:00:00Z"));
        account.setUpdated(new Date());

        Map<String, Object> map = ClassMapper.getBeanMapper(Account.class).serialize(account, PropertyNamingStrategies.NONE);

        assertFalse(map.containsKey("version"), map.toString());
        assertTrue(map.containsKey("owner"));
        assertTrue(map.containsKey("updated"));
    }

    @Test
    void versionPropertyIsExposed() {
        assertEquals("version", ClassMapper.getBeanMapper(Account.class).getVersion().orElseThrow());
        assertTrue(ClassMapper.getBeanMapper(StringBean.class).getVersion().isEmpty());
    }

    @Test
    void timestampVersionAccepted() {
        BeanMapper<TimestampVersion> mapper = ClassMapper.getBeanMapper(TimestampVersion.class);
        TimestampVersion value = new TimestampVersion();
        value.setId("x");
        value.setName("n");
        value.setVersion(Timestamp.ofTimeSecondsAndNanos(1, 2));
        assertFalse(mapper.serialize(value, PropertyNamingStrategies.NONE).containsKey("version"));
    }

    @Test
    void storedVersionKeyIsIgnoredOnRead() {
        Account account = NamingStrategyClassMapper.convertToCustomClass(
                Map.of("owner", "ann", "version", "legacy"), Account.class, null, PropertyNamingStrategies.NONE);

        assertEquals("ann", account.getOwner());
        assertEquals(null, account.getVersion());
    }

    @Data
    static class StringBean {
        private String name;
    }
}
