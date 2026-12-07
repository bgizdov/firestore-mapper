package in.kuros.jfirebase.it.entity;

import in.kuros.jfirebase.entity.CreateTime;
import in.kuros.jfirebase.entity.Entity;
import in.kuros.jfirebase.entity.Id;
import in.kuros.jfirebase.entity.UpdateTime;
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
