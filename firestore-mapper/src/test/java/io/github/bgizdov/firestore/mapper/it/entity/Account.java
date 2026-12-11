package io.github.bgizdov.firestore.mapper.it.entity;

import io.github.bgizdov.firestore.mapper.entity.Entity;
import io.github.bgizdov.firestore.mapper.entity.Id;
import io.github.bgizdov.firestore.mapper.entity.UpdateTime;
import io.github.bgizdov.firestore.mapper.entity.Version;
import lombok.Data;

import java.time.Instant;
import java.util.Date;

@Data
@Entity("account")
public class Account {

    @Id
    private String id;
    private String owner;
    private Long balance;
    @Version
    private Instant version;
    @UpdateTime
    private Date updated;
}
