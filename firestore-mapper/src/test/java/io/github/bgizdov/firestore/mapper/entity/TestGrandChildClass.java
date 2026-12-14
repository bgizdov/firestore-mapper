package io.github.bgizdov.firestore.mapper.entity;

import lombok.Data;

/** A class parent under a literal parent: pre_test/{testId}/{prefix}child/{childId}/{prefix}grandchild. */
@Data
@Entity("grandchild")
public class TestGrandChildClass {
    @Id
    private String id;
    @Parent(TestChildClass.class)
    private String childId;
    @IdReference(collection = "pre_test")
    private String testId;
}
