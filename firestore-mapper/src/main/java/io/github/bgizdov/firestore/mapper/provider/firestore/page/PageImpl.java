package io.github.bgizdov.firestore.mapper.provider.firestore.page;

import io.github.bgizdov.firestore.mapper.query.Page;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.function.Function;

/** A fetched page; the next one starts after {@code nextCursor}, the same values its token holds. */
final class PageImpl<R> implements Page<R> {

    private final List<R> items;
    private final PageToken nextCursor;
    private final String nextToken;
    private final Function<PageToken, Page<R>> fetcher;

    PageImpl(final List<R> items, final PageToken nextCursor, final Function<PageToken, Page<R>> fetcher) {
        this.items = Collections.unmodifiableList(new ArrayList<>(items));
        this.nextCursor = nextCursor;
        this.nextToken = nextCursor == null ? null : nextCursor.encode();
        this.fetcher = fetcher;
    }

    @Override
    public List<R> getItems() {
        return items;
    }

    @Override
    public boolean hasNext() {
        return nextCursor != null;
    }

    @Override
    public Page<R> next() {
        if (nextCursor == null) {
            throw new NoSuchElementException("This is the last page");
        }
        return fetcher.apply(nextCursor);
    }

    @Override
    public Optional<String> nextPageToken() {
        return Optional.ofNullable(nextToken);
    }
}
