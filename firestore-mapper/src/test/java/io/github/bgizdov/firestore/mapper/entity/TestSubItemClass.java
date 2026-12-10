package io.github.bgizdov.firestore.mapper.entity;

import lombok.Data;

/** Two levels of class parents: test/{testId}/item/{itemId}/sub. */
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
