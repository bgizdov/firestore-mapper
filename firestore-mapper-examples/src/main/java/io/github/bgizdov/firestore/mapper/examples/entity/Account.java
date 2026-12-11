package io.github.bgizdov.firestore.mapper.examples.entity;

import io.github.bgizdov.firestore.mapper.entity.Entity;
import io.github.bgizdov.firestore.mapper.entity.Id;
import io.github.bgizdov.firestore.mapper.entity.Version;
import lombok.Data;

import java.time.Instant;

// tag::account[]
@Data
@Entity("account")
public class Account {

    @Id
    private String accountId;
    private Long balance;

    @Version
    private Instant version;
}
// end::account[]
