package ke.ac.kisii.library.service.book.impl;

import ke.ac.kisii.library.dto.request.BookInput;
import ke.ac.kisii.library.dto.request.BookPatch;
import ke.ac.kisii.library.dto.request.PageQuery;
import ke.ac.kisii.library.dto.response.BookResponse;
import ke.ac.kisii.library.dto.response.PagedResponse;
import ke.ac.kisii.library.entity.book.Book;
import ke.ac.kisii.library.enums.LoanStatus;
import ke.ac.kisii.library.enums.ReservationStatus;
import ke.ac.kisii.library.exception.BadRequestException;
import ke.ac.kisii.library.exception.ConflictException;
import ke.ac.kisii.library.exception.ErrorCode;
import ke.ac.kisii.library.exception.NotFoundException;
import ke.ac.kisii.library.mapper.book.BookMapper;
import ke.ac.kisii.library.repository.author.AuthorRepository;
import ke.ac.kisii.library.repository.book.BookRepository;
import ke.ac.kisii.library.repository.book.BookSpecifications;
import ke.ac.kisii.library.repository.category.CategoryRepository;
import ke.ac.kisii.library.repository.loan.LoanRepository;
import ke.ac.kisii.library.repository.reservation.ReservationRepository;
import ke.ac.kisii.library.service.book.BookService;
import ke.ac.kisii.library.service.reservation.impl.ReservationQueue;
import ke.ac.kisii.library.util.Paging;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BookServiceImpl implements BookService {

    /** Sort keys the client may use, mapped to entity fields. */
    private static final Map<String, String> SORT_FIELDS = Map.of(
            "id", "id",
            "title", "title",
            "isbn", "isbn",
            "publisher", "publisher",
            "publishedYear", "publishedYear",
            "totalCopies", "totalCopies",
            "availableCopies", "availableCopies");

    private static final List<ReservationStatus> OPEN_RESERVATIONS =
            List.of(ReservationStatus.WAITING, ReservationStatus.READY);

    private final BookRepository books;
    private final CategoryRepository categories;
    private final AuthorRepository authors;
    private final LoanRepository loans;
    private final ReservationRepository reservations;
    private final ReservationQueue reservationQueue;
    private final BookMapper mapper;

    @Override
    public PagedResponse<BookResponse> listBooks(String q, Long categoryId, String sort, PageQuery pageQuery) {
        var page = books.findAll(BookSpecifications.matching(q, categoryId),
                Paging.of(pageQuery, parseSort(sort)));
        return Paging.toResponse(page, pageQuery, mapper::toResponse);
    }

    @Override
    @Transactional
    public BookResponse createBook(BookInput input) {
        checkReferences(input.categoryId(), input.authorIds());
        Book book = mapper.toEntity(input);
        if (book.getIsbn() != null && books.existsByIsbn(book.getIsbn())) {
            throw duplicateIsbn();
        }
        try {
            return mapper.toResponse(books.saveAndFlush(book));
        } catch (DataIntegrityViolationException ex) {
            throw duplicateIsbn();
        }
    }

    @Override
    public BookResponse getBook(Long bookId) {
        return books.findById(bookId)
                .map(mapper::toResponse)
                .orElseThrow(() -> NotFoundException.of("Book", bookId));
    }

    @Override
    @Transactional
    public BookResponse replaceBook(Long bookId, BookInput input) {
        Book book = books.findByIdForUpdate(bookId).orElseThrow(() -> NotFoundException.of("Book", bookId));
        checkReferences(input.categoryId(), input.authorIds());
        String isbn = blankToNull(input.isbn());
        // Checked before changing the entity, so the check query does not flush a half-applied update.
        if (isbn != null && books.existsByIsbnAndIdNot(isbn, bookId)) {
            throw duplicateIsbn();
        }
        mapper.applyInput(book, input);
        changeStock(book, input.totalCopies());
        return saveAndMap(book);
    }

    @Override
    @Transactional
    public BookResponse updateBook(Long bookId, BookPatch patch) {
        Book book = books.findByIdForUpdate(bookId).orElseThrow(() -> NotFoundException.of("Book", bookId));
        if (patch.categoryId() != null && patch.categoryId().isPresent()) {
            checkReferences(patch.categoryId().get(), null);
        }
        mapper.applyPatch(book, patch);
        if (patch.totalCopies() != null) {
            changeStock(book, patch.totalCopies());
        }
        return saveAndMap(book);
    }

    @Override
    @Transactional
    public void deleteBook(Long bookId) {
        Book book = books.findByIdForUpdate(bookId).orElseThrow(() -> NotFoundException.of("Book", bookId));
        if (loans.existsByBookIdAndStatus(bookId, LoanStatus.ACTIVE)
                || reservations.existsByBookIdAndStatusIn(bookId, OPEN_RESERVATIONS)) {
            throw inUse("The book has active loans or open reservations");
        }
        try {
            books.delete(book);
            books.flush();
        } catch (DataIntegrityViolationException ex) {
            // Past loans and fines still point at the book; keeping that history matters more than deleting.
            throw inUse("The book has loan history and cannot be deleted");
        }
    }

    // ---- helpers -----------------------------------------------------------------------------

    private BookResponse saveAndMap(Book book) {
        try {
            return mapper.toResponse(books.saveAndFlush(book));
        } catch (DataIntegrityViolationException ex) {
            throw duplicateIsbn();
        }
    }

    /**
     * Sets the new stock level. Copies out on loan or held for reservations are kept: the new total
     * cannot be lower than that, and the available count moves by the same amount as the total.
     */
    private void changeStock(Book book, int newTotal) {
        int unavailable = book.getTotalCopies() - book.getAvailableCopies();
        if (newTotal < unavailable) {
            throw new BadRequestException("totalCopies cannot be lower than the " + unavailable
                    + " copies currently on loan");
        }
        boolean increased = newTotal > book.getTotalCopies();
        book.setTotalCopies(newTotal);
        book.setAvailableCopies(newTotal - unavailable);
        if (increased) {
            reservationQueue.promoteNext(book); // new copies may satisfy people who are waiting
        }
    }

    private void checkReferences(Long categoryId, Collection<Long> authorIds) {
        if (categoryId != null && !categories.existsById(categoryId)) {
            throw new BadRequestException("categoryId " + categoryId + " does not exist");
        }
        if (authorIds != null && !authorIds.isEmpty()) {
            Set<Long> distinct = new LinkedHashSet<>(authorIds);
            if (authors.findAllById(distinct).size() != distinct.size()) {
                throw new BadRequestException("One or more authorIds do not exist");
            }
        }
    }

    private Sort parseSort(String sort) {
        if (sort == null || sort.isBlank()) {
            return Sort.by("id");
        }
        String trimmed = sort.trim();
        boolean descending = trimmed.startsWith("-");
        String key = descending ? trimmed.substring(1) : trimmed;
        String field = SORT_FIELDS.get(key);
        if (field == null) {
            throw new BadRequestException("Unknown sort field. Allowed: " + new TreeSet<>(SORT_FIELDS.keySet()));
        }
        Sort primary = descending ? Sort.by(field).descending() : Sort.by(field).ascending();
        return field.equals("id") ? primary : primary.and(Sort.by("id"));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static ConflictException duplicateIsbn() {
        return new ConflictException(ErrorCode.DUPLICATE_ISBN, "A book with this ISBN already exists");
    }

    private static ConflictException inUse(String message) {
        return new ConflictException(ErrorCode.BOOK_IN_USE, message);
    }
}