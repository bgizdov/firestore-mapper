package io.github.bgizdov.firestore.mapper.examples.it;

import com.google.cloud.firestore.Firestore;
import io.github.bgizdov.firestore.mapper.PersistenceService;
import io.github.bgizdov.firestore.mapper.examples.entity.Book;
import io.github.bgizdov.firestore.mapper.examples.entity.Book_;
import io.github.bgizdov.firestore.mapper.metadata.SetAttribute;
import io.github.bgizdov.firestore.mapper.metadata.UpdateAttribute;
import io.github.bgizdov.firestore.mapper.provider.firestore.PersistenceServiceFactory;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Modifier;
import java.util.List;
import java.util.Map;

import static io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder.collection;
import static org.assertj.core.api.Assertions.assertThat;

/** A generated metadata class with a service created without packages, under the default naming. */
class GeneratedMetadataIT extends EmulatorSupport {

    @Override
    protected PersistenceService createService(final Firestore firestore) {
        return PersistenceServiceFactory.create(firestore);
    }

    private Book book(final String id, final String title, final int year) {
        final Book book = new Book();
        book.setBookId(id);
        book.setTitle(title);
        book.setPublishedYear(year);
        book.setNotes(Map.of("ada", "loved it"));
        return book;
    }

    @Test
    void metadataClassIsTheGeneratedOne() {
        assertThat(Modifier.isFinal(Book_.class.getModifiers())).isTrue();
        assertThat(Book_.publishedYear.getDeclaringType()).isEqualTo(Book.class);
    }

    @Test
    void writeAndQueryByGeneratedAttribute() {
        service.create(book("b1", "Dune", 1965));
        service.create(book("b2", "Emma", 1815));

        final List<Book> found = service.find(collection(Book.class).whereEqualTo(Book_.title, "Dune"));
        final List<Book> old = service.find(collection(Book.class).whereLessThan(Book_.publishedYear, 1900));

        assertThat(found).extracting(Book::getBookId).containsExactly("b1");
        assertThat(old).extracting(Book::getBookId).containsExactly("b2");
        assertThat(rawDocument("book/b1")).containsEntry("title", "Dune").containsEntry("publishedYear", 1965L);
    }

    @Test
    void attributeUpdate() {
        service.create(book("b1", "Dune", 1965));

        service.update(UpdateAttribute.<Book, String, String>withKeys(Book_.bookId, "b1").update(Book_.publishedYear, 1966));

        assertThat(rawDocument("book/b1")).containsEntry("publishedYear", 1966L).containsEntry("title", "Dune");
    }

    @Test
    void mapAttributeUpdate() {
        service.create(book("b1", "Dune", 1965));

        service.set(SetAttribute.<Book, String, String>withKeys(Book_.bookId, "b1").set(Book_.notes, "grace", "a classic"));

        assertThat(rawDocument("book/b1")).containsEntry("notes", Map.of("ada", "loved it", "grace", "a classic"));
    }
}
