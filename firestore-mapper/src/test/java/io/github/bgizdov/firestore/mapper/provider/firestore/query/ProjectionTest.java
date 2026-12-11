package io.github.bgizdov.firestore.mapper.provider.firestore.query;

import static io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder.collection;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.bgizdov.firestore.mapper.it.entity.Person;
import io.github.bgizdov.firestore.mapper.it.entity.PersonSummary;
import io.github.bgizdov.firestore.mapper.it.entity.Product;
import io.github.bgizdov.firestore.mapper.provider.firestore.EntityHelper;
import io.github.bgizdov.firestore.mapper.util.PropertyNamingStrategies;
import java.util.Date;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class ProjectionTest {

    record Unknown(String name, String nickname) { }

    record WithId(String personId) { }

    record Converted(String name, Object price) { }

    record Timed(String name, Date lastModified) { }

    @AfterEach
    void restoreNaming() {
        EntityHelper.INSTANCE.setPropertyNamingStrategy(null);
    }

    @Test
    void unknownComponentRejected() {
        assertThatThrownBy(() -> collection(Person.class).project(Unknown.class))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("Record component 'nickname' of Unknown is not a property of Person");
    }

    @Test
    void idComponentRejected() {
        assertThatThrownBy(() -> collection(Person.class).project(WithId.class))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("'personId'");
    }

    @Test
    void convertedComponentRejected() {
        assertThatThrownBy(() -> collection(Product.class).project(Converted.class))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("'price'")
            .hasMessageContaining("@Convert");
    }

    @Test
    void selectsStoredNamesOfComponents() {
        EntityHelper.INSTANCE.setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);
        final ProjectionImpl<Person, Timed> projection =
            (ProjectionImpl<Person, Timed>) collection(Person.class).project(Timed.class);
        assertThat(projection.getSelectedFields()).containsExactly("name", "last_modified");
        assertThat(projection.getResultType()).isEqualTo(Timed.class);
    }

    @Test
    void projectDoesNotModifyQuery() {
        final QueryBuilder<Person> query = collection(Person.class);
        final ProjectionImpl<Person, PersonSummary> projection =
            (ProjectionImpl<Person, PersonSummary>) query.project(PersonSummary.class);
        assertThat(projection.getQuery()).isSameAs(query);
        assertThat(projection.getSelectedFields()).containsExactly("name", "age");
        assertThat(query.getResultType()).isEqualTo(Person.class);
    }
}
