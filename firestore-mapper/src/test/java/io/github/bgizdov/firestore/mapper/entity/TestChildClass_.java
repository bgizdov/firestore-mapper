package io.github.bgizdov.firestore.mapper.entity;

import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.Attributes;
import io.github.bgizdov.firestore.mapper.metadata.Metadata;

@Metadata(TestChildClass.class)
public class TestChildClass_ {
    public static final Attribute<TestChildClass, String> id = Attributes.attribute(TestChildClass.class, "id");
    public static final Attribute<TestChildClass, String> testId = Attributes.attribute(TestChildClass.class, "testId");
    public static final Attribute<TestChildClass, String> value = Attributes.attribute(TestChildClass.class, "value");
}
