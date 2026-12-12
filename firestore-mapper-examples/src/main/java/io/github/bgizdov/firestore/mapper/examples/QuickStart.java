package io.github.bgizdov.firestore.mapper.examples;

import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.FirestoreOptions;
import io.github.bgizdov.firestore.mapper.PersistenceService;
import io.github.bgizdov.firestore.mapper.examples.entity.Book;
import io.github.bgizdov.firestore.mapper.examples.entity.Book_;
import io.github.bgizdov.firestore.mapper.provider.firestore.PersistenceServiceFactory;
import io.github.bgizdov.firestore.mapper.provider.firestore.query.QueryBuilder;

import java.util.List;

public class QuickStart {

    public static void main(final String[] args) {
        // tag::quickstart[]
        final Firestore firestore = FirestoreOptions.getDefaultInstance().getService();
        final PersistenceService service = PersistenceServiceFactory.create(firestore);

        final Book book = new Book();
        book.setTitle("Dune");
        book.setPublishedYear(1965);
        service.create(book);

        final List<Book> classics = service.find(QueryBuilder.collection(Book.class).whereLessThan(Book_.publishedYear, 1970));
        System.out.println(classics);
        // end::quickstart[]
    }
}
