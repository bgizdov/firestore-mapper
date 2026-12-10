package io.github.bgizdov.firestore.mapper.it.entity;

import io.github.bgizdov.firestore.mapper.entity.Entity;
import io.github.bgizdov.firestore.mapper.entity.Id;
import io.github.bgizdov.firestore.mapper.entity.Parent;
import lombok.Data;

/** Names its parent by a literal collection, which writes use exactly as given. */
@Data
@Entity("staff")
public class LiteralParentEmployee {

    @Id
    private String staffId;

    @Parent(collection = "fu_person")
    private String personId;

    private Integer salary;
}
