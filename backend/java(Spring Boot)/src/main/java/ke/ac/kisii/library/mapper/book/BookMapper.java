package ke.ac.kisii.library.mapper.book;

import ke.ac.kisii.library.dto.request.BookInput;
import ke.ac.kisii.library.dto.request.BookPatch;
import ke.ac.kisii.library.dto.response.BookResponse;
import ke.ac.kisii.library.entity.book.Book;
import org.springframework.stereotype.Service;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;

/**
 * Stock (totalCopies / availableCopies) is deliberately NOT touched by applyInput and applyPatch:
 * changing it needs the book row locked and the available count adjusted, which BookService does.
 */
@Service
public class BookMapper {

    public BookResponse toResponse(Book book) {
        List<Long> authorIds = book.getAuthorIds().stream().sorted().toList();
        return new BookResponse(
                book.getId(),
                book.getIsbn(),
                book.getTitle(),
                book.getDescription(),
                book.getPublisher(),
                book.getPublishedYear(),
                book.getCategoryId(),
                authorIds,
                book.getTotalCopies(),
                book.getAvailableCopies());
    }

    /** New book: all copies start available. */
    public Book toEntity(BookInput input) {
        Book book = new Book();
        applyInput(book, input);
        int copies = input.totalCopies() != null ? input.totalCopies() : 1;
        book.setTotalCopies(copies);
        book.setAvailableCopies(copies);
        return book;
    }

    /** Full replacement of the descriptive fields and the author list (PUT). */
    public void applyInput(Book book, BookInput input) {
        book.setIsbn(blankToNull(input.isbn()));
        book.setTitle(input.title().trim());
        book.setDescription(input.description());
        book.setPublisher(blankToNull(input.publisher()));
        book.setPublishedYear(input.publishedYear());
        book.setCategoryId(input.categoryId());
        book.getAuthorIds().clear();
        if (input.authorIds() != null) {
            book.getAuthorIds().addAll(new LinkedHashSet<>(input.authorIds()));
        }
    }

    /** Partial update (PATCH). categoryId: null = unchanged, Optional.empty() = clear, Optional.of(id) = set. */
    public void applyPatch(Book book, BookPatch patch) {
        if (patch.title() != null) {
            book.setTitle(patch.title().trim());
        }
        if (patch.description() != null) {
            book.setDescription(patch.description());
        }
        if (patch.publisher() != null) {
            book.setPublisher(blankToNull(patch.publisher()));
        }
        if (patch.publishedYear() != null) {
            book.setPublishedYear(patch.publishedYear());
        }
        Optional<Long> category = patch.categoryId();
        if (category != null) {
            book.setCategoryId(category.orElse(null));
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}