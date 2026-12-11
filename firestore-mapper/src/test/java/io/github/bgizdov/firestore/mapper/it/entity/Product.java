package io.github.bgizdov.firestore.mapper.it.entity;

import io.github.bgizdov.firestore.mapper.convert.Convert;
import io.github.bgizdov.firestore.mapper.entity.Entity;
import io.github.bgizdov.firestore.mapper.entity.Id;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Data
@Entity("product")
public class Product {

    @Id
    private String id;
    private String name;
    @Convert(MoneyConverter.class)
    private Money price;
    @Convert(MoneyConverter.class)
    private List<Money> history;
    @Convert(MoneyConverter.class)
    private Map<String, Money> regional;
    private Instant releasedAt;
    private BigDecimal weight;
    private Integer stock;
    private Double rating;
    private String category;
}
