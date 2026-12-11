package io.github.bgizdov.firestore.mapper.it;

import static io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder.collection;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.bgizdov.firestore.mapper.it.entity.Dimensions;
import io.github.bgizdov.firestore.mapper.it.entity.Parcel;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

class RecordIT extends EmulatorTestSupport {

    @Test
    void parcelRoundTrip() {
        final Parcel parcel = new Parcel();
        parcel.setId("p1");
        parcel.setSize(new Dimensions(1.5, 2.5, "cm"));
        parcel.setBoxes(List.of(new Dimensions(1, 2, "cm"), new Dimensions(3, 4, "m")));
        parcel.setByRoom(Map.of("kitchen", new Dimensions(5, 6, "m")));
        service.create(parcel);

        final Map<String, Object> raw = rawDocument("parcel/p1");
        assertThat(raw.get("size")).isEqualTo(Map.of("width", 1.5, "height", 2.5, "unit", "cm"));
        assertThat(raw.get("boxes")).isEqualTo(List.of(
            Map.of("width", 1.0, "height", 2.0, "unit", "cm"),
            Map.of("width", 3.0, "height", 4.0, "unit", "m")));
        assertThat(raw.get("byRoom")).isEqualTo(Map.of("kitchen", Map.of("width", 5.0, "height", 6.0, "unit", "m")));

        assertThat(service.findById(collection(Parcel.class).withId("p1")).get()).isEqualTo(parcel);
    }
}
