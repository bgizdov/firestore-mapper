package io.github.bgizdov.firestore.mapper.examples.entity;

import io.github.bgizdov.firestore.mapper.entity.Entity;
import io.github.bgizdov.firestore.mapper.entity.Id;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

// tag::invoice[]
@Data
@Entity("invoice")
public class Invoice {

    @Id
    private String invoiceId;

    private BigDecimal total;
    private LocalDate dueDate;
    private LocalDateTime paidAt;
    private List<String> tags;
    private Map<String, Integer> quantities;
}
// end::invoice[]
