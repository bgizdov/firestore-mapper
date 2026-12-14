package io.github.bgizdov.firestore.mapper.entity;

import lombok.Data;

/** Two levels of class parents: {prefix}test/{testId}/{prefix}item/{itemId}/{prefix}sub. */
@Data
@Entity("sub")
public class TestSubItemClass {
    @Id
    private String id;
    @Parent(TestItemClass.class)
    private String itemId;
    @IdReference(TestClass.class)
    private String testId;
}
