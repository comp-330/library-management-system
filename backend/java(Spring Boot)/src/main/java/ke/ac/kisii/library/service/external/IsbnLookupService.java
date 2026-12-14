package ke.ac.kisii.library.service.external;

import ke.ac.kisii.library.dto.request.BookInput;

public interface IsbnLookupService {

    /** Pre-fill data only; nothing is saved. No match: NotFoundException (404). */
    BookInput lookupBookByIsbn(String isbn);
}