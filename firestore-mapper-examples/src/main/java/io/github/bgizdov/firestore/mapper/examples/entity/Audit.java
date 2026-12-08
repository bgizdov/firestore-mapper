package io.github.bgizdov.firestore.mapper.examples.entity;

import io.github.bgizdov.firestore.mapper.entity.CreateTime;
import io.github.bgizdov.firestore.mapper.entity.Entity;
import io.github.bgizdov.firestore.mapper.entity.Id;
import io.github.bgizdov.firestore.mapper.entity.Temporal;
import io.github.bgizdov.firestore.mapper.entity.TemporalType;
import io.github.bgizdov.firestore.mapper.entity.Transient;
import io.github.bgizdov.firestore.mapper.entity.UpdateTime;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Date;

// tag::audit[]
@Data
@Entity("audit")
public class Audit {

    @Id
    private String id;

    @CreateTime
    private LocalDateTime createdAt;
    @UpdateTime
    private LocalDateTime updatedAt;

    @Temporal(TemporalType.DATE)
    private Date day;
    @Temporal(TemporalType.LOCAL_DATE)
    private LocalDate reviewDate;

    @Transient
    private String note;
    private transient String cache;
}
// end::audit[]
