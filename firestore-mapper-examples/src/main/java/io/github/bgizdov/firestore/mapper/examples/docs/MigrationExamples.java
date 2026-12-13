package io.github.bgizdov.firestore.mapper.examples.docs;

import com.google.cloud.firestore.Firestore;
import io.github.bgizdov.firestore.mapper.examples.entity.Employee;
import io.github.bgizdov.firestore.mapper.examples.entity.Timesheet;
import io.github.bgizdov.firestore.mapper.migration.MoveReport;
import io.github.bgizdov.firestore.mapper.migration.PrefixedChildMover;
import io.github.bgizdov.firestore.mapper.provider.firestore.PersistenceConfig;
import io.github.bgizdov.firestore.mapper.util.PropertyNamingStrategies;

public class MigrationExamples {

    public MoveReport movePrefixedChildren(final Firestore firestore) {
        // tag::mover[]
        // the settings of the 3.0 service that will read the moved documents
        final PersistenceConfig config = PersistenceConfig.builder()
            .collectionPrefix("fu_")
            .namingStrategy(PropertyNamingStrategies.SNAKE_CASE)
            .build();
        final PrefixedChildMover.Builder mover = PrefixedChildMover.builder(firestore, config)
            .entityClasses(Employee.class, Timesheet.class); // every entity with a class-named parent

        final MoveReport plan = mover.dryRun(true).run(); // reports, writes nothing
        plan.planned().forEach(move -> System.out.println(move.from() + " -> " + move.to()));

        final MoveReport report = mover.dryRun(false).run();
        System.out.println(report.moved() + " moved, " + report.skippedExisting().size() + " skipped");
        // end::mover[]
        return report;
    }
}
