package io.github.bgizdov.firestore.mapper.it.entity;

import io.github.bgizdov.firestore.mapper.entity.Entity;
import io.github.bgizdov.firestore.mapper.entity.Id;
import io.github.bgizdov.firestore.mapper.entity.Temporal;
import io.github.bgizdov.firestore.mapper.entity.TemporalType;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Entity("schedule")
public class Schedule {

    @Id
    private String id;
    @Temporal(TemporalType.LOCAL_DATE)
    private LocalDate day;
    @Temporal(TemporalType.LOCAL_DATE_TIME)
    private LocalDateTime moment;
}
