package io.github.bgizdov.firestore.mapper.examples.it;

import io.github.bgizdov.firestore.mapper.entity.Entity;
import io.github.bgizdov.firestore.mapper.entity.Id;
import lombok.Data;

import java.util.Map;

/** Used by the SNAKE_CASE test. Its metadata class, {@code SnakeCaseBook_}, is generated. */
@Data
@Entity("snake_case_book")
public class SnakeCaseBook {

    @Id
    private String bookId;
    private String displayTitle;
    private Integer publishedYear;
    private Map<String, String> readerNotes;
}
