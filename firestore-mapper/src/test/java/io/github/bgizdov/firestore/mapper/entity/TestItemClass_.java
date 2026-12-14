package io.github.bgizdov.firestore.mapper.entity;

import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.Attributes;
import io.github.bgizdov.firestore.mapper.metadata.Metadata;

@Metadata(TestItemClass.class)
public class TestItemClass_ {
    public static final Attribute<TestItemClass, String> id = Attributes.attribute(TestItemClass.class, "id");
    public static final Attribute<TestItemClass, String> testId = Attributes.attribute(TestItemClass.class, "testId");
    public static final Attribute<TestItemClass, String> value = Attributes.attribute(TestItemClass.class, "value");
}
