package io.github.bgizdov.firestore.mapper.it.entity;

import io.github.bgizdov.firestore.mapper.metadata.Attribute;
import io.github.bgizdov.firestore.mapper.metadata.Metadata;

import java.time.Instant;

@Metadata(SnakeMetric.class)
public class SnakeMetric_ {

    public static volatile Attribute<SnakeMetric, String> id;
    public static volatile Attribute<SnakeMetric, String> firstName;
    public static volatile Attribute<SnakeMetric, Integer> scoreValue;
    public static volatile Attribute<SnakeMetric, Dimensions> boxSize;
    public static volatile Attribute<SnakeMetric, Instant> version;
}
