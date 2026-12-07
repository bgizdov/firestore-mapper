package io.github.bgizdov.firestore.mapper.it.entity;

import io.github.bgizdov.firestore.mapper.entity.Entity;
import io.github.bgizdov.firestore.mapper.entity.Id;
import lombok.Data;

@Data
@Entity("holder")
public class Holder {

    @Id
    private String id;
    private Shape shape;
}
