package io.github.bgizdov.firestore.mapper.entity;

import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.Attributes;
import io.github.bgizdov.firestore.mapper.metadata.MapAttribute;
import io.github.bgizdov.firestore.mapper.metadata.Metadata;

@Metadata(TestClass.class)
public class TestClass_ {
    public static final Attribute<TestClass, String> testId = Attributes.attribute(TestClass.class, "testId");
    public static final Attribute<TestClass, String> testValue = Attributes.attribute(TestClass.class, "testValue");
    public static final MapAttribute<TestClass, String, String> testMap =
            Attributes.mapAttribute(TestClass.class, "testMap");
}
