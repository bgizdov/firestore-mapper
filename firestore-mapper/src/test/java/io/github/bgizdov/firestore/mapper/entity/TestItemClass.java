package io.github.bgizdov.firestore.mapper.entity;

import lombok.Data;

/** A sub-collection entity that names its parent by class: {prefix}test/{testId}/{prefix}item/{id}. */
@Data
@Entity("item")
public class TestItemClass {
    @Id
    private String id;
    @Parent(TestClass.class)
    private String testId;
    private String value;
}
