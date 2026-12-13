package io.github.bgizdov.firestore.mapper.examples.it;

import com.google.cloud.firestore.Firestore;
import io.github.bgizdov.firestore.mapper.PersistenceService;
import io.github.bgizdov.firestore.mapper.metadata.SetAttribute;
import io.github.bgizdov.firestore.mapper.metadata.UpdateAttribute;
import io.github.bgizdov.firestore.mapper.provider.firestore.PersistenceConfig;
import io.github.bgizdov.firestore.mapper.provider.firestore.PersistenceServiceFactory;
import io.github.bgizdov.firestore.mapper.util.PropertyNamingStrategies;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder.collection;
import static org.assertj.core.api.Assertions.assertThat;

/** A generated metadata class with a service created from a config, under SNAKE_CASE. */
class GeneratedMetadataSnakeCaseIT extends EmulatorSupport {

    @Override
    protected PersistenceService createService(final Firestore firestore) {
        return PersistenceServiceFactory.create(firestore,
            PersistenceConfig.builder().namingStrategy(PropertyNamingStrategies.SNAKE_CASE).build());
    }

    /** The naming strategy is JVM-wide; put the default back for the other tests. */
    @AfterEach
    void restoreDefaultNaming() {
        PersistenceServiceFactory.create(firestore);
    }

    private SnakeCaseBook book(final String id, final String title, final int year) {
        final SnakeCaseBook book = new SnakeCaseBook();
        book.setBookId(id);
        book.setDisplayTitle(title);
        book.setPublishedYear(year);
        book.setReaderNotes(Map.of("ada", "loved it"));
        return book;
    }

    @Test
    void writeAndQueryByGeneratedAttribute() {
        service.create(book("b1", "Dune", 1965));
        service.create(book("b2", "Emma", 1815));

        final List<SnakeCaseBook> found = service.find(
            collection(SnakeCaseBook.class).whereEqualTo(SnakeCaseBook_.displayTitle, "Dune"));

        assertThat(found).extracting(SnakeCaseBook::getBookId).containsExactly("b1");
        assertThat(found.get(0).getReaderNotes()).isEqualTo(Map.of("ada", "loved it"));
        assertThat(rawDocument("snake_case_book/b1"))
            .containsEntry("display_title", "Dune")
            .containsEntry("published_year", 1965L)
            .doesNotContainKey("displayTitle");
    }

    @Test
    void attributeUpdate() {
        service.create(book("b1", "Dune", 1965));

        service.update(UpdateAttribute.<SnakeCaseBook, String, String>withKeys(SnakeCaseBook_.bookId, "b1")
            .update(SnakeCaseBook_.publishedYear, 1966));

        assertThat(rawDocument("snake_case_book/b1"))
            .containsEntry("published_year", 1966L)
            .doesNotContainKey("publishedYear");
    }

    @Test
    void mapAttributeUpdate() {
        service.create(book("b1", "Dune", 1965));

        service.set(SetAttribute.<SnakeCaseBook, String, String>withKeys(SnakeCaseBook_.bookId, "b1")
            .set(SnakeCaseBook_.readerNotes, "grace", "a classic"));

        assertThat(rawDocument("snake_case_book/b1"))
            .containsEntry("reader_notes", Map.of("ada", "loved it", "grace", "a classic"))
            .doesNotContainKey("readerNotes");
    }
}
