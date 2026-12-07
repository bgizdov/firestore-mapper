package in.kuros.jfirebase.it.entity;

import in.kuros.jfirebase.entity.Entity;
import in.kuros.jfirebase.entity.Id;
import lombok.Data;

@Data
@Entity("holder")
public class Holder {

    @Id
    private String id;
    private Shape shape;
}
