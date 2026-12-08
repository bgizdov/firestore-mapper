package io.github.bgizdov.firestore.mapper.examples.entity;

import io.github.bgizdov.firestore.mapper.entity.Entity;
import io.github.bgizdov.firestore.mapper.entity.Id;
import io.github.bgizdov.firestore.mapper.entity.Parent;
import lombok.Data;

@Data
@Entity("pet")
public class Pet {

    @Id
    private String petId;

    // tag::parent[]
    @Parent(Person.class)
    private String personId;
    // end::parent[]
}
