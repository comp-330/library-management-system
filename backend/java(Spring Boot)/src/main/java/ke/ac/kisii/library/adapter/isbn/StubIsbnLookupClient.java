package ke.ac.kisii.library.adapter.isbn;

import ke.ac.kisii.library.dto.request.BookInput;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Synthetic ISBN data for development. A real client would call a public ISBN service. */
@Component
@ConditionalOnProperty(prefix = "library.adapters", name = "isbn", havingValue = "stub", matchIfMissing = true)
public class StubIsbnLookupClient implements IsbnLookupClient {

    private static final Map<String, BookInput> BOOKS = Map.of(
            "9780000000101", sample("9780000000101", "Introduction to Algorithms (sample)", "Sample Press", 2009),
            "9780000000102", sample("9780000000102", "A History of East Africa (sample)", "Sample Press", 1998),
            "9780000000103", sample("9780000000103", "Principles of Biology (sample)", "Sample Press", 2015));

    @Override
    public Optional<BookInput> lookup(String isbn) {
        return Optional.ofNullable(BOOKS.get(isbn));
    }

    private static BookInput sample(String isbn, String title, String publisher, int year) {
        return new BookInput(isbn, title, "Synthetic record for development.", publisher, year,
                null, List.of(), 1);
    }
}