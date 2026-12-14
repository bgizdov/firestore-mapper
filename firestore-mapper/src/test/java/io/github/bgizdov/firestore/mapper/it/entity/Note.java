package io.github.bgizdov.firestore.mapper.it.entity;

import io.github.bgizdov.firestore.mapper.convert.Convert;
import io.github.bgizdov.firestore.mapper.entity.CreateTime;
import io.github.bgizdov.firestore.mapper.entity.Entity;
import io.github.bgizdov.firestore.mapper.entity.Id;
import io.github.bgizdov.firestore.mapper.entity.Temporal;
import io.github.bgizdov.firestore.mapper.entity.TemporalType;
import io.github.bgizdov.firestore.mapper.entity.Transient;
import io.github.bgizdov.firestore.mapper.entity.UpdateTime;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Date;

/** A record entity using the field annotations on its components. */
@Entity("note")
public record Note(@Id String id, String noteText, Integer stars,
                   @CreateTime Date created, @UpdateTime LocalDateTime updated,
                   @Convert(MoneyConverter.class) Money price,
                   @Temporal(TemporalType.LOCAL_DATE) LocalDate day,
                   @Transient String scratch) {

    /** A note with only an id, a text and stars. */
    public static Note of(final String id, final String noteText, final Integer stars) {
        return new Note(id, noteText, stars, null, null, null, null, null);
    }
}
