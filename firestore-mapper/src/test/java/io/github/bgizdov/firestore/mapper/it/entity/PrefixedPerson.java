package io.github.bgizdov.firestore.mapper.it.entity;

import io.github.bgizdov.firestore.mapper.entity.CreateTime;
import io.github.bgizdov.firestore.mapper.entity.Entity;
import io.github.bgizdov.firestore.mapper.entity.Id;
import io.github.bgizdov.firestore.mapper.entity.UpdateTime;
import lombok.Data;

import java.util.Date;
import java.util.List;

@Data
@Entity("person")
public class PrefixedPerson {

    @Id
    private String personId;
    private String name;
    private Integer age;
    private List<String> tags;

    @CreateTime
    private Date created;
    @UpdateTime
    private Date lastModified;
}
