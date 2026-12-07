package in.kuros.jfirebase.it.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class Circle extends Shape {

    private Double radius;
}
