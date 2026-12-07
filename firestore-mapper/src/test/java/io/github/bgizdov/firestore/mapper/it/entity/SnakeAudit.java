package io.github.bgizdov.firestore.mapper.it.entity;

import io.github.bgizdov.firestore.mapper.entity.CreateTime;
import io.github.bgizdov.firestore.mapper.entity.Entity;
import io.github.bgizdov.firestore.mapper.entity.Id;
import io.github.bgizdov.firestore.mapper.entity.UpdateTime;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Entity("audit")
public class SnakeAudit {

    @Id
    private String id;
    private String displayName;

    @CreateTime
    private LocalDateTime createdAt;
    @UpdateTime
    private LocalDateTime updatedAt;

    private BigDecimal amount;
}
