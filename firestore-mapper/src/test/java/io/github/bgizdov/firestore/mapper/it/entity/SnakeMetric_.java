package io.github.bgizdov.firestore.mapper.it.entity;

import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.Attributes;
import io.github.bgizdov.firestore.mapper.metadata.Metadata;

import java.time.Instant;

@Metadata(SnakeMetric.class)
public class SnakeMetric_ {

    public static final Attribute<SnakeMetric, String> id = Attributes.attribute(SnakeMetric.class, "id");
    public static final Attribute<SnakeMetric, String> firstName = Attributes.attribute(SnakeMetric.class, "firstName");
    public static final Attribute<SnakeMetric, Integer> scoreValue =
            Attributes.attribute(SnakeMetric.class, "scoreValue");
    public static final Attribute<SnakeMetric, Dimensions> boxSize = Attributes.attribute(SnakeMetric.class, "boxSize");
    public static final Attribute<SnakeMetric, Instant> version = Attributes.attribute(SnakeMetric.class, "version");
}
