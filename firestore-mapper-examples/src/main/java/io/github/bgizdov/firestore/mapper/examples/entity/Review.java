package io.github.bgizdov.firestore.mapper.examples.entity;

import io.github.bgizdov.firestore.mapper.entity.CreateTime;
import io.github.bgizdov.firestore.mapper.entity.Entity;
import io.github.bgizdov.firestore.mapper.entity.Id;
import io.github.bgizdov.firestore.mapper.entity.UpdateTime;

import java.util.Date;

// tag::review[]
@Entity("review")
public record Review(
        @Id String reviewId,
        String text,
        Integer stars,
        @CreateTime Date created,
        @UpdateTime Date updated) {

    public Review withText(final String newText) {
        return new Review(reviewId, newText, stars, created, updated);
    }
}
// end::review[]
