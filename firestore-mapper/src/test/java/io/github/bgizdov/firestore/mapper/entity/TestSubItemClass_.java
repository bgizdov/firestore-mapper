package io.github.bgizdov.firestore.mapper.entity;

import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.Attributes;
import io.github.bgizdov.firestore.mapper.metadata.Metadata;

@Metadata(TestSubItemClass.class)
public class TestSubItemClass_ {
    public static final Attribute<TestSubItemClass, String> id = Attributes.attribute(TestSubItemClass.class, "id");
    public static final Attribute<TestSubItemClass, String> itemId =
            Attributes.attribute(TestSubItemClass.class, "itemId");
    public static final Attribute<TestSubItemClass, String> testId =
            Attributes.attribute(TestSubItemClass.class, "testId");
}
