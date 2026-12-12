package io.github.bgizdov.firestore.mapper.examples.it;

import io.github.bgizdov.firestore.mapper.entity.Entity;
import io.github.bgizdov.firestore.mapper.entity.Id;
import lombok.Data;

import java.util.Map;

/**
 * Used only under SNAKE_CASE: a class's mapping is cached with the naming strategy in force when it is first used,
 * so the default-naming test keeps to {@code Book}. Its metadata class, {@code SnakeCaseBook_}, is generated.
 */
@Data
@Entity("snake_case_book")
public class SnakeCaseBook {

    @Id
    private String bookId;
    private String displayTitle;
    private Integer publishedYear;
    private Map<String, String> readerNotes;
}
