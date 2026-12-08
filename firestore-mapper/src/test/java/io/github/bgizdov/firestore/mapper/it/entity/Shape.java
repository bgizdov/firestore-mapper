package io.github.bgizdov.firestore.mapper.it.entity;

import io.github.bgizdov.firestore.mapper.entity.Entity;
import io.github.bgizdov.firestore.mapper.entity.Id;
import io.github.bgizdov.firestore.mapper.entity.TypeResolver;
import lombok.Data;

@Data
@Entity("shape")
@TypeResolver(ShapeResolver.class)
public class Shape {

    @Id
    private String id;
    private String kind;
}
