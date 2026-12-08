package io.github.bgizdov.firestore.mapper.examples.entity;

import io.github.bgizdov.firestore.mapper.entity.Entity;
import io.github.bgizdov.firestore.mapper.entity.Id;
import lombok.Data;

@Data
@Entity("vehicle")
public class Vehicle {

    @Id
    private String id;
    private String plate;
}
