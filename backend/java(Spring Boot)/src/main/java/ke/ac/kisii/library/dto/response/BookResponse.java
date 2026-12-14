package ke.ac.kisii.library.dto.response;

import java.util.List;

/** The contract's Book: every BookInput field plus id and availableCopies. */
public record BookResponse(
        Long id,
        String isbn,
        String title,
        String description,
        String publisher,
        Integer publishedYear,
        Long categoryId,
        List<Long> authorIds,
        Integer totalCopies,
        Integer availableCopies) {
}