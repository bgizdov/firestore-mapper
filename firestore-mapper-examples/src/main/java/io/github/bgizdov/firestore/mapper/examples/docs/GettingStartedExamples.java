package io.github.bgizdov.firestore.mapper.examples.docs;

import com.google.cloud.NoCredentials;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.FirestoreOptions;
import io.github.bgizdov.firestore.mapper.PersistenceService;
import io.github.bgizdov.firestore.mapper.examples.entity.Book;
import io.github.bgizdov.firestore.mapper.examples.entity.Book_;
import io.github.bgizdov.firestore.mapper.metadata.UpdateAttribute;
import io.github.bgizdov.firestore.mapper.provider.firestore.PersistenceServiceFactory;
import io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder;

import java.util.List;
import java.util.Optional;

public class GettingStartedExamples {

    public PersistenceService createService() {
        // tag::create-service[]
        final Firestore firestore = FirestoreOptions.getDefaultInstance().getService();
        final PersistenceService service = PersistenceServiceFactory.create(firestore);
        // end::create-service[]
        return service;
    }

    public PersistenceService createServiceWithPackages(final Firestore firestore) {
        // tag::create-service-packages[]
        final PersistenceService service = PersistenceServiceFactory.create(firestore, "io.github.bgizdov.firestore.mapper.examples.entity");
        // end::create-service-packages[]
        return service;
    }

    public Optional<Book> saveAndRead(final PersistenceService service) {
        // tag::create-and-find[]
        final Book book = new Book();
        book.setTitle("Dune");
        book.setPublishedYear(1965);
        final Book created = service.create(book);

        final Optional<Book> found = service.findById(
                QueryBuilder.collection(Book.class).withId(created.getBookId()));
        // end::create-and-find[]
        return found;
    }

    public List<Book> queryAndUpdate(final PersistenceService service) {
        // tag::query-and-update[]
        final List<Book> dune = service.find(QueryBuilder.collection(Book.class).whereEqualTo(Book_.title, "Dune"));

        service.update(UpdateAttribute.<Book, String, String>withKeys(Book_.bookId, dune.get(0).getBookId())
                .update(Book_.publishedYear, 1966));
        // end::query-and-update[]
        return dune;
    }

    public PersistenceService createServiceForEmulator(final String emulatorHost) {
        // tag::emulator[]
        final Firestore firestore = FirestoreOptions.newBuilder()
                .setProjectId("demo-project")
                .setHost(emulatorHost) // for example "localhost:8080"
                .setCredentials(NoCredentials.getInstance())
                .build()
                .getService();
        final PersistenceService service = PersistenceServiceFactory.create(firestore);
        // end::emulator[]
        return service;
    }
}
