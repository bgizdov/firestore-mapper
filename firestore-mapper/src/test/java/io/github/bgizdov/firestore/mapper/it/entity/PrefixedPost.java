package io.github.bgizdov.firestore.mapper.it.entity;

import io.github.bgizdov.firestore.mapper.entity.CreateTime;
import io.github.bgizdov.firestore.mapper.entity.Entity;
import io.github.bgizdov.firestore.mapper.entity.Id;
import io.github.bgizdov.firestore.mapper.entity.Parent;
import lombok.Data;

import java.util.Date;

/** A class child with a {@code Date} create time: person/{personId}/post/{postId}. */
@Data
@Entity("post")
public class PrefixedPost {

    @Id
    private String postId;

    @Parent(PrefixedPerson.class)
    private String personId;

    private String title;

    @CreateTime
    private Date postedAt;
}
