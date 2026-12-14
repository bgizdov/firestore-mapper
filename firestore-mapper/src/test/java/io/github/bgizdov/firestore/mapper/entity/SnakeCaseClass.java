package io.github.bgizdov.firestore.mapper.entity;

import lombok.Data;

import java.util.Date;
import java.util.Map;

/** A class with camelCase properties, used by AttributeValueHelperTest to check the SNAKE_CASE stored names. */
@Data
@Entity("snake_case")
public class SnakeCaseClass {
    @Id
    private String id;
    private String displayName;
    private Map<String, String> someLabels;
    @Temporal(TemporalType.DATE)
    private Date birthDay;
    @UpdateTime
    private Date lastModified;
}
