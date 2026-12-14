package ke.ac.kisii.library.controller.book;

import jakarta.validation.Valid;
import ke.ac.kisii.library.dto.request.BookInput;
import ke.ac.kisii.library.dto.request.BookPatch;
import ke.ac.kisii.library.dto.request.PageQuery;
import ke.ac.kisii.library.dto.response.BookResponse;
import ke.ac.kisii.library.dto.response.PagedResponse;
import ke.ac.kisii.library.security.Access;
import ke.ac.kisii.library.service.book.BookService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/books")
@RequiredArgsConstructor
public class BookController {

    private final BookService bookService;

    @GetMapping
    @PreAuthorize(Access.AUTHENTICATED)
    public PagedResponse<BookResponse> listBooks(@RequestParam(required = false) String q,
                                                 @RequestParam(required = false) Long categoryId,
                                                 @RequestParam(required = false) String sort,
                                                 @Valid PageQuery pageQuery) {
        return bookService.listBooks(q, categoryId, sort, pageQuery);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(Access.LIBRARIAN)
    public BookResponse createBook(@Valid @RequestBody BookInput input) {
        return bookService.createBook(input);
    }

    @GetMapping("/{bookId}")
    @PreAuthorize(Access.AUTHENTICATED)
    public BookResponse getBook(@PathVariable Long bookId) {
        return bookService.getBook(bookId);
    }

    @PutMapping("/{bookId}")
    @PreAuthorize(Access.LIBRARIAN)
    public BookResponse replaceBook(@PathVariable Long bookId,
                                    @Valid @RequestBody BookInput input) {
        return bookService.replaceBook(bookId, input);
    }

    @PatchMapping("/{bookId}")
    @PreAuthorize(Access.LIBRARIAN)
    public BookResponse updateBook(@PathVariable Long bookId,
                                   @Valid @RequestBody BookPatch patch) {
        return bookService.updateBook(bookId, patch);
    }

    @DeleteMapping("/{bookId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(Access.LIBRARIAN)
    public void deleteBook(@PathVariable Long bookId) {
        bookService.deleteBook(bookId);
    }
}