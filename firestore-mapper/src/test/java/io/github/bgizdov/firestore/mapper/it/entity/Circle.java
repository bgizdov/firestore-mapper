package io.github.bgizdov.firestore.mapper.it.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class Circle extends Shape {

    private Double radius;
}
