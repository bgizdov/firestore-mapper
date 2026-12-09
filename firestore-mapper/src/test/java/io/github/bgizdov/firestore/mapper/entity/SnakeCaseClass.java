package io.github.bgizdov.firestore.mapper.entity;

import lombok.Data;

import java.util.Date;
import java.util.Map;

/**
 * Only AttributeValueHelperTest uses this class. It builds the cached mapping under SNAKE_CASE, so
 * no other test may touch it.
 */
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
