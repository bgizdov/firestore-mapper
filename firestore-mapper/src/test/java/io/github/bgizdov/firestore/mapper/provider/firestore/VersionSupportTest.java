package io.github.bgizdov.firestore.mapper.provider.firestore;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.api.gax.grpc.GrpcStatusCode;
import com.google.api.gax.rpc.ApiException;
import com.google.api.gax.rpc.ApiExceptionFactory;
import com.google.cloud.NoCredentials;
import com.google.cloud.Timestamp;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.FirestoreOptions;
import com.google.cloud.firestore.Precondition;
import io.github.bgizdov.firestore.mapper.exception.OptimisticLockException;
import io.github.bgizdov.firestore.mapper.it.entity.Account;
import io.grpc.Status;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import org.junit.jupiter.api.Test;

class VersionSupportTest {

    private static ApiException apiException(final Status.Code code) {
        return ApiExceptionFactory.createException(new RuntimeException("rpc"), GrpcStatusCode.of(code), false);
    }

    @Test
    void nullVersionMessage() {
        final Account account = new Account();
        account.setId("a1");

        assertThatThrownBy(() -> VersionSupport.precondition(account, "account/a1"))
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("Account account/a1 has no version: read it first, or use create");
    }

    @Test
    void preconditionUsesVersion() {
        final Account account = new Account();
        account.setVersion(Instant.ofEpochSecond(10, 123_456_000));

        assertThat(VersionSupport.precondition(account, "account/a1"))
            .isEqualTo(Precondition.updatedAt(Timestamp.ofTimeSecondsAndNanos(10, 123_456_000)));
    }

    @Test
    void failedPreconditionIsConflict() {
        assertThat(VersionSupport.isConflict(apiException(Status.Code.FAILED_PRECONDITION))).isTrue();
    }

    @Test
    void notFoundIsConflict() {
        assertThat(VersionSupport.isConflict(apiException(Status.Code.NOT_FOUND))).isTrue();
    }

    @Test
    void otherStatusIsNotConflict() {
        assertThat(VersionSupport.isConflict(apiException(Status.Code.INVALID_ARGUMENT))).isFalse();
        assertThat(VersionSupport.isConflict(apiException(Status.Code.ABORTED))).isFalse();
        assertThat(VersionSupport.isConflict(new IllegalStateException("no rpc"))).isFalse();
    }

    @Test
    void causeChainIsWalked() {
        final Throwable wrapped = new ExecutionException(
            new RuntimeException("firestore", apiException(Status.Code.FAILED_PRECONDITION)));

        assertThat(VersionSupport.isConflict(wrapped)).isTrue();
    }

    @Test
    void emptyUpdateRejected() throws Exception {
        final Firestore firestore = FirestoreOptions.newBuilder()
            .setProjectId("unit").setHost("localhost:1")
            .setCredentials(NoCredentials.getInstance()).build().getService();
        try {
            final Precondition precondition = Precondition.updatedAt(Timestamp.ofTimeSecondsAndNanos(1, 0));

            assertThatThrownBy(() -> VersionSupport.update(firestore.batch(), firestore.document("account/a1"),
                    Map.of(), precondition))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Versioned update of account/a1 has no stored field to write");
        } finally {
            firestore.close();
        }
    }

    @Test
    void conflictNamesPathsAndKeepsCause() {
        final Throwable cause = new ExecutionException(apiException(Status.Code.NOT_FOUND));

        final OptimisticLockException e = VersionSupport.conflict(List.of("account/a1", "account/a2"), cause);

        assertThat(e).hasMessage("Document(s) account/a1, account/a2 changed or deleted since read");
        assertThat(e.getCause()).isSameAs(cause);
    }
}
