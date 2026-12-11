package io.github.bgizdov.firestore.mapper.it.entity;

import io.github.bgizdov.firestore.mapper.entity.Entity;
import io.github.bgizdov.firestore.mapper.entity.Id;
import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
@Entity("parcel")
public class Parcel {

    @Id
    private String id;
    private Dimensions size;
    private List<Dimensions> boxes;
    private Map<String, Dimensions> byRoom;
}
