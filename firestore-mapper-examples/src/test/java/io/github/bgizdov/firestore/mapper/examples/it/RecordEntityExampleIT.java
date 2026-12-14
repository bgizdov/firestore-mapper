package io.github.bgizdov.firestore.mapper.examples.it;

import com.google.cloud.firestore.Firestore;
import io.github.bgizdov.firestore.mapper.PersistenceService;
import io.github.bgizdov.firestore.mapper.examples.docs.EntityExamples;
import io.github.bgizdov.firestore.mapper.examples.entity.Review;
import io.github.bgizdov.firestore.mapper.examples.entity.Review_;
import io.github.bgizdov.firestore.mapper.provider.firestore.PersistenceServiceFactory;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Modifier;
import java.util.List;

import static io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder.collection;
import static org.assertj.core.api.Assertions.assertThat;

/** The record entity samples of the docs, with the metadata class the processor generates from the components. */
class RecordEntityExampleIT extends EmulatorSupport {

    private final EntityExamples examples = new EntityExamples();

    @Override
    protected PersistenceService createService(final Firestore firestore) {
        return PersistenceServiceFactory.create(firestore);
    }

    @Test
    void theMetadataClassIsGeneratedFromTheComponents() throws Exception {
        assertThat(Modifier.isFinal(Review_.class.getModifiers())).isTrue();
        assertThat(Review_.stars.getField()).isEqualTo(Review.class.getDeclaredField("stars"));
        assertThat(Review_.reviewId.getDeclaringType()).isEqualTo(Review.class);
    }

    @Test
    void createReturnsANewRecordWithTheIdAndTimes() {
        final Review created = examples.createReview(service);

        assertThat(created.reviewId()).isNotNull();
        assertThat(created.text()).isEqualTo("Clear and short");
        assertThat(created.created()).isNotNull().isEqualTo(created.updated());
        assertThat(rawDocument("review/" + created.reviewId()))
                .containsEntry("reviewId", created.reviewId())
                .containsEntry("text", "Clear and short")
                .containsEntry("stars", 5L);
    }

    @Test
    void setWritesTheUpdateTimeAndLeavesTheRecordAsItWas() {
        final Review created = examples.createReview(service);

        final Review edited = examples.editReview(service, created);

        assertThat(edited.updated()).isEqualTo(created.updated());
        final Review read = service.findById(collection(Review.class).withId(created.reviewId())).orElseThrow();
        assertThat(read.text()).isEqualTo("Clear, short and correct");
        assertThat(read.created()).isEqualTo(created.created());
        assertThat(read.updated()).isAfterOrEqualTo(created.updated());
    }

    @Test
    void queryByAGeneratedComponentAttribute() {
        final Review five = examples.createReview(service);
        service.create(new Review("r2", "Too long", 2, null, null));

        final List<Review> found = examples.findFiveStars(service);

        assertThat(found).extracting(Review::reviewId).containsExactly(five.reviewId());
    }
}
