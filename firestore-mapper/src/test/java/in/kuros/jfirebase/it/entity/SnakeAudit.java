package in.kuros.jfirebase.it.entity;

import in.kuros.jfirebase.entity.CreateTime;
import in.kuros.jfirebase.entity.Entity;
import in.kuros.jfirebase.entity.Id;
import in.kuros.jfirebase.entity.UpdateTime;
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
