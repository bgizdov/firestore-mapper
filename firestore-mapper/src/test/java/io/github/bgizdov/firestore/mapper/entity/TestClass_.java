package io.github.bgizdov.firestore.mapper.entity;

import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.MapAttribute;
import io.github.bgizdov.firestore.mapper.metadata.Metadata;

@Metadata(TestClass.class)
public class TestClass_ {
    @Id
    public static volatile Attribute<TestClass, String> testId;
    public static volatile Attribute<TestClass, String> testValue;
    public static volatile MapAttribute<TestClass, String, String> testMap;
}
