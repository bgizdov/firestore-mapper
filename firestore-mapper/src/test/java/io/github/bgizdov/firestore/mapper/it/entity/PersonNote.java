package io.github.bgizdov.firestore.mapper.it.entity;

import io.github.bgizdov.firestore.mapper.entity.Entity;
import io.github.bgizdov.firestore.mapper.entity.Id;
import io.github.bgizdov.firestore.mapper.entity.Parent;

/** A record entity in a sub-collection of {@link Person}. */
@Entity("person_note")
public record PersonNote(@Id String id, @Parent(Person.class) String personId, String noteText) {
}
