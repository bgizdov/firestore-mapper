package in.kuros.jfirebase.it.entity;

import in.kuros.jfirebase.entity.Entity;
import in.kuros.jfirebase.entity.Id;
import in.kuros.jfirebase.entity.JFirebaseTypeResolver;
import lombok.Data;

@Data
@Entity("shape")
@JFirebaseTypeResolver(ShapeResolver.class)
public class Shape {

    @Id
    private String id;
    private String kind;
}
