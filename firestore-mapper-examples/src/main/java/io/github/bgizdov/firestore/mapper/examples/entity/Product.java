package io.github.bgizdov.firestore.mapper.examples.entity;

import io.github.bgizdov.firestore.mapper.convert.Convert;
import io.github.bgizdov.firestore.mapper.entity.Entity;
import io.github.bgizdov.firestore.mapper.entity.Id;
import lombok.Data;

// tag::product[]
@Data
@Entity("product")
public class Product {

    @Id
    private String productId;

    @Convert(MoneyConverter.class)
    private Money price;
}
// end::product[]
