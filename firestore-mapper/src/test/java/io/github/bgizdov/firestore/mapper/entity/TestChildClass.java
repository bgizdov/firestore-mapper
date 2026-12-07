package io.github.bgizdov.firestore.mapper.entity;

import lombok.Data;

@Data
@Entity("child")
public class TestChildClass {
    @Id
    private String id;
    @Parent(collection = "pre_test", collectionParent = @CollectionParent(TestClass.class))
    private String testId;
    private String value;
}
