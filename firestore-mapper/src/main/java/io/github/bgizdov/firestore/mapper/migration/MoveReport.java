package io.github.bgizdov.firestore.mapper.migration;

import java.util.List;

/**
 * What a {@link PrefixedChildMover} run did.
 *
 * @param moved           the documents copied to the 3.0 path and deleted from the old one; zero for a dry run
 * @param skippedExisting the documents whose 3.0 path already holds a document: left where they are, the 3.0
 *                        document wins
 * @param planned         the moves a dry run would make, old path to new path; empty for a run that writes
 */
public record MoveReport(long moved, List<Move> skippedExisting, List<Move> planned) {

    public MoveReport {
        skippedExisting = List.copyOf(skippedExisting);
        planned = List.copyOf(planned);
    }

    /**
     * One document's move.
     *
     * @param from the path the 2.x layout stored it under
     * @param to   the path the 3.0 layout stores it under
     */
    public record Move(String from, String to) {
    }
}
