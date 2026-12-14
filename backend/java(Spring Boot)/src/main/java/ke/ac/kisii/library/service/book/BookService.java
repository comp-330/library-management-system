package ke.ac.kisii.library.service.book;

import ke.ac.kisii.library.dto.request.BookInput;
import ke.ac.kisii.library.dto.request.BookPatch;
import ke.ac.kisii.library.dto.request.PageQuery;
import ke.ac.kisii.library.dto.response.BookResponse;
import ke.ac.kisii.library.dto.response.PagedResponse;

public interface BookService {

    /** q matches title, author name or ISBN. An unknown sort field is a BadRequestException (400). */
    PagedResponse<BookResponse> listBooks(String q, Long categoryId, String sort, PageQuery pageQuery);

    /** Duplicate ISBN: ConflictException (409). Unknown categoryId or authorIds: BadRequestException (400). */
    BookResponse createBook(BookInput input);

    BookResponse getBook(Long bookId);

    BookResponse replaceBook(Long bookId, BookInput input);

    BookResponse updateBook(Long bookId, BookPatch patch);

    /** Active loans or open reservations: ConflictException (409). */
    void deleteBook(Long bookId);
}