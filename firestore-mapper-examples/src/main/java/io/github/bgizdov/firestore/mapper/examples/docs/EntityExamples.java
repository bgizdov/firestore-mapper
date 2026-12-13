package io.github.bgizdov.firestore.mapper.examples.docs;

import static io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder.collection;

import io.github.bgizdov.firestore.mapper.PersistenceService;
import io.github.bgizdov.firestore.mapper.examples.entity.Audit;
import io.github.bgizdov.firestore.mapper.examples.entity.Car;
import io.github.bgizdov.firestore.mapper.examples.entity.Review;
import io.github.bgizdov.firestore.mapper.examples.entity.Review_;
import java.util.List;

public class EntityExamples {

    public Audit createWithOwnId(final PersistenceService service) {
        // tag::own-id[]
        final Audit audit = new Audit();
        audit.setId("2026-12-08-review");
        final Audit created = service.create(audit);
        // end::own-id[]
        return created;
    }

    public Car createCar(final PersistenceService service) {
        // tag::create-car[]
        final Car car = new Car();
        car.setPlate("CB 1234 AB");
        car.setDoors(4);
        service.create(car); // stored in "car", because Car has its own @Entity
        // end::create-car[]
        return car;
    }

    public Review createReview(final PersistenceService service) {
        // tag::create-record[]
        final Review draft = new Review(null, "Clear and short", 5, null, null);
        final Review created = service.create(draft); // a new record: draft still has no id
        final String generatedId = created.reviewId();
        // end::create-record[]
        return created;
    }

    public Review editReview(final PersistenceService service, final Review created) {
        // tag::set-record[]
        final Review edited = created.withText("Clear, short and correct");
        service.set(edited); // writes a new update time; edited keeps the one it had
        // end::set-record[]
        return edited;
    }

    public List<Review> findFiveStars(final PersistenceService service) {
        // tag::query-record[]
        final List<Review> fiveStars = service.find(collection(Review.class).whereEqualTo(Review_.stars, 5));
        // end::query-record[]
        return fiveStars;
    }
}
