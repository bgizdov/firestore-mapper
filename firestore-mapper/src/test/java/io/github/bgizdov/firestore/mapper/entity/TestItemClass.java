package io.github.bgizdov.firestore.mapper.entity;

import lombok.Data;

/** A sub-collection entity that names its parent by class, so the parent segment is unprefixed. */
@Data
@Entity("item")
public class TestItemClass {
    @Id
    private String id;
    @Parent(TestClass.class)
    private String testId;
    private String value;
}
