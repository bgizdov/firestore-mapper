package io.github.bgizdov.firestore.mapper.it.entity;

import io.github.bgizdov.firestore.mapper.entity.CreateTime;
import io.github.bgizdov.firestore.mapper.entity.Entity;
import io.github.bgizdov.firestore.mapper.entity.Id;
import io.github.bgizdov.firestore.mapper.entity.Parent;
import lombok.Data;

import java.time.LocalDateTime;

/** A class child with a {@code LocalDateTime} create time: person/{personId}/log_entry/{entryId}. */
@Data
@Entity("log_entry")
public class PrefixedLogEntry {

    @Id
    private String entryId;

    @Parent(PrefixedPerson.class)
    private String personId;

    @CreateTime
    private LocalDateTime loggedAt;
}
