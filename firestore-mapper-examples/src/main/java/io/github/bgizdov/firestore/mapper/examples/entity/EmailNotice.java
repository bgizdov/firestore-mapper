package io.github.bgizdov.firestore.mapper.examples.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class EmailNotice extends Notice {

    private String address;
}
