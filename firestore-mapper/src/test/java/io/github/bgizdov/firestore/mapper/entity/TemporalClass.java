package io.github.bgizdov.firestore.mapper.entity;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Date;

@Data
@Entity("temporal")
public class TemporalClass {
    @Id
    private String id;
    @Temporal(TemporalType.DATE)
    private Date birthDay;
    @Temporal(TemporalType.LOCAL_DATE)
    private LocalDate localDay;
    @Temporal(TemporalType.LOCAL_DATE_TIME)
    private LocalDateTime localMoment;
}
