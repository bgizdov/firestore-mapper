package io.github.bgizdov.firestore.mapper.examples.entity;

import io.github.bgizdov.firestore.mapper.entity.Entity;
import lombok.Data;
import lombok.EqualsAndHashCode;

// tag::car[]
@Data
@EqualsAndHashCode(callSuper = true)
@Entity("car")
public class Car extends Vehicle {

    private Integer doors;
}
// end::car[]
