package io.github.bgizdov.firestore.mapper.examples.entity;

import io.github.bgizdov.firestore.mapper.entity.Entity;
import io.github.bgizdov.firestore.mapper.entity.Id;
import lombok.Data;

import java.util.Map;

/** Has no hand-written metadata class: firestore-mapper-processor generates {@code Book_}. */
// tag::book[]
@Data
@Entity("book")
public class Book {

    @Id
    private String bookId;
    private String title;
    private Integer publishedYear;
    private Map<String, String> notes;
}
// end::book[]
