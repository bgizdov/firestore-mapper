package io.github.bgizdov.firestore.mapper.it;

import com.google.cloud.NoCredentials;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.FirestoreOptions;
import io.github.bgizdov.firestore.mapper.PersistenceService;
import io.github.bgizdov.firestore.mapper.provider.firestore.PersistenceServiceFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.testcontainers.containers.FirestoreEmulatorContainer;
import org.testcontainers.utility.DockerImageName;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Map;
import java.util.concurrent.ExecutionException;

/**
 * Base class for integration tests against the Firestore emulator.
 * One emulator container is started per JVM and every document is deleted before each test.
 */
public abstract class EmulatorTestSupport {

    private static final String PROJECT_ID = "firestore-mapper-it";
    private static final DockerImageName EMULATOR_IMAGE =
        DockerImageName.parse("gcr.io/google.com/cloudsdktool/google-cloud-cli:594.0.0-emulators");

    private static final FirestoreEmulatorContainer EMULATOR = new FirestoreEmulatorContainer(EMULATOR_IMAGE);

    static {
        // Started once per JVM; Testcontainers' Ryuk reaper removes the container on JVM exit.
        EMULATOR.start();
    }

    protected Firestore firestore;
    protected PersistenceService service;

    @BeforeEach
    void setUpEmulator() throws IOException {
        resetEmulator();
        firestore = FirestoreOptions.newBuilder()
            .setProjectId(PROJECT_ID)
            .setHost(EMULATOR.getEmulatorEndpoint())
            .setCredentials(NoCredentials.getInstance())
            .build()
            .getService();
        service = createService(firestore);
    }

    @AfterEach
    void closeFirestore() throws Exception {
        if (firestore != null) {
            firestore.close();
        }
    }

    protected PersistenceService createService(final Firestore firestore) {
        return PersistenceServiceFactory.create(firestore, "io.github.bgizdov.firestore.mapper.it.entity");
    }

    /** Returns the stored fields of the document read with the plain SDK, or null if it does not exist. */
    protected Map<String, Object> rawDocument(final String path) {
        try {
            final DocumentSnapshot snapshot = firestore.document(path).get().get();
            return snapshot.exists() ? snapshot.getData() : null;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted reading " + path, e);
        } catch (ExecutionException e) {
            throw new IllegalStateException("Failed to read " + path, e);
        }
    }

    private static void resetEmulator() throws IOException {
        final URL url = new URL("http://" + EMULATOR.getEmulatorEndpoint()
            + "/emulator/v1/projects/" + PROJECT_ID + "/databases/(default)/documents");
        final HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        try {
            connection.setRequestMethod("DELETE");
            final int status = connection.getResponseCode();
            if (status != 200) {
                throw new IOException("Emulator reset failed with HTTP " + status);
            }
        } finally {
            connection.disconnect();
        }
    }
}
