package io.github.bgizdov.firestore.mapper.examples.docs;

import io.github.bgizdov.firestore.mapper.PersistenceService;
import io.github.bgizdov.firestore.mapper.examples.entity.Audit;
import io.github.bgizdov.firestore.mapper.examples.entity.Car;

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
}
