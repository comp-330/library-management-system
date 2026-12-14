package ke.ac.kisii.library.adapter.isbn;

import ke.ac.kisii.library.dto.request.BookInput;

import java.util.Optional;

public interface IsbnLookupClient {

    /** The isbn is already normalised (digits and X only). Empty = no match. */
    Optional<BookInput> lookup(String isbn);
}