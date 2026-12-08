package io.github.bgizdov.firestore.mapper.examples.entity;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import lombok.Data;

// tag::notice[]
@Data
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
    @JsonSubTypes.Type(value = EmailNotice.class, name = "email"),
    @JsonSubTypes.Type(value = SmsNotice.class, name = "sms")
})
public class Notice {

    private String type;
    private String text;
}
// end::notice[]
