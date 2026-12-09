package io.github.bgizdov.firestore.mapper.entity;

import lombok.Data;

import java.util.Date;

@Data
@Entity("temporal")
public class TemporalClass {
    @Id
    private String id;
    @Temporal(TemporalType.DATE)
    private Date birthDay;
}
