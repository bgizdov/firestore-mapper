package io.github.bgizdov.firestore.mapper.it.entity;

import io.github.bgizdov.firestore.mapper.entity.CreateTime;
import io.github.bgizdov.firestore.mapper.entity.Entity;
import io.github.bgizdov.firestore.mapper.entity.Id;
import io.github.bgizdov.firestore.mapper.entity.UpdateTime;
import io.github.bgizdov.firestore.mapper.entity.Version;

import java.time.Instant;
import java.util.Date;

/** A record entity with optimistic locking. */
@Entity("versioned_note")
public record VersionedNote(@Id String id, String noteText,
                            @CreateTime Date created, @UpdateTime Date updated,
                            @Version Instant version) {

    /** This note with another text, keeping its id, times and version. */
    public VersionedNote withText(final String text) {
        return new VersionedNote(id, text, created, updated, version);
    }
}
