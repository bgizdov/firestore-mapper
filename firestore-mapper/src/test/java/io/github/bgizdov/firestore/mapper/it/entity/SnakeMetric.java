package io.github.bgizdov.firestore.mapper.it.entity;

import io.github.bgizdov.firestore.mapper.entity.Entity;
import io.github.bgizdov.firestore.mapper.entity.Id;
import io.github.bgizdov.firestore.mapper.entity.Version;
import lombok.Data;

import java.time.Instant;

@Data
@Entity("snake_metric")
public class SnakeMetric {

    @Id
    private String id;
    private String firstName;
    private Integer scoreValue;
    private Dimensions boxSize;
    @Version
    private Instant version;
}
