package io.github.bgizdov.firestore.mapper.provider.firestore.query;

import static io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder.collection;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.bgizdov.firestore.mapper.it.entity.Account;
import io.github.bgizdov.firestore.mapper.it.entity.Person;
import io.github.bgizdov.firestore.mapper.it.entity.PersonSummary;
import io.github.bgizdov.firestore.mapper.it.entity.Product;
import io.github.bgizdov.firestore.mapper.provider.firestore.PersistenceConfig;
import io.github.bgizdov.firestore.mapper.util.PropertyNamingStrategies;
import com.google.cloud.NoCredentials;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.FirestoreOptions;
import java.util.Date;
import org.junit.jupiter.api.Test;

class ProjectionTest {

    record Empty() { }

    record Hidden(String name, String secret) { }

    public static class Thing {
        private String name;
        @io.github.bgizdov.firestore.mapper.entity.Transient
        private String secret;

        public String getName() { return name; }
        public void setName(final String name) { this.name = name; }
        public String getSecret() { return secret; }
        public void setSecret(final String secret) { this.secret = secret; }
    }

    record Unknown(String name, String nickname) { }

    record WithId(String personId) { }

    record Converted(String name, Object price) { }

    record Timed(String name, Date lastModified) { }

    record Versioned(String owner, java.time.Instant version) { }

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
            .hasMessage("Record component 'personId' of WithId is the @Id of Person;"
                + " the document id is not a stored field");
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
        final ProjectionImpl<Person, Timed> projection =
            (ProjectionImpl<Person, Timed>) collection(Person.class).project(Timed.class);
        assertThat(projection.getSelectedFields(PropertyNamingStrategies.SNAKE_CASE))
            .containsExactly("name", "last_modified");
        assertThat(projection.getSelectedFields(PropertyNamingStrategies.NONE)).containsExactly("name", "lastModified");
        assertThat(projection.getResultType()).isEqualTo(Timed.class);
    }

    @Test
    void projectDoesNotModifyQuery() {
        final QueryBuilder<Person> query = collection(Person.class);
        final ProjectionImpl<Person, PersonSummary> projection =
            (ProjectionImpl<Person, PersonSummary>) query.project(PersonSummary.class);
        assertThat(projection.getQuery()).isSameAs(query);
        assertThat(projection.getSelectedFields(PropertyNamingStrategies.NONE)).containsExactly("name", "age");
        assertThat(query.getResultType()).isEqualTo(Person.class);
    }

    @Test
    void emptyRecordRejected() {
        assertThatThrownBy(() -> collection(Person.class).project(Empty.class))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Empty");
    }

    @Test
    void versionComponentRejected() {
        assertThatThrownBy(() -> collection(Account.class).project(Versioned.class))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("Record component 'version' of Versioned is not a property of Account");
    }

    @Test
    void transientComponentRejected() {
        assertThatThrownBy(() -> collection("thing", Thing.class).project(Hidden.class))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("Record component 'secret' of Hidden is not a property of Thing");
    }

    @Test
    void firestoreQuerySelectsStoredNamesOnTheQuery() throws Exception {
        final Firestore firestore = FirestoreOptions.newBuilder()
            .setProjectId("unit").setHost("localhost:1")
            .setCredentials(NoCredentials.getInstance()).build().getService();
        try {
            final ProjectionImpl<Person, PersonSummary> projection = (ProjectionImpl<Person, PersonSummary>)
                collection(Person.class).whereEqualTo("name", "Ann").project(PersonSummary.class);

            assertThat(projection.toFirestoreQuery(firestore, PersistenceConfig.builder().build())).isEqualTo(
                firestore.collection("person").whereEqualTo("name", "Ann").select("name", "age"));
            assertThat(projection.toFirestoreQuery(firestore, PersistenceConfig.builder().collectionPrefix("fu_")
                    .namingStrategy(PropertyNamingStrategies.UPPER_CAMEL_CASE).build())).isEqualTo(
                firestore.collection("fu_person").whereEqualTo("name", "Ann").select("Name", "Age"));
        } finally {
            firestore.close();
        }
    }
}
