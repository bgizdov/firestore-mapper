package io.github.bgizdov.firestore.mapper.examples.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class SmsNotice extends Notice {

    private String phone;
}
