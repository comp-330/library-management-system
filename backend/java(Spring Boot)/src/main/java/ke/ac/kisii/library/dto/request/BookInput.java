package ke.ac.kisii.library.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Used by createBook and replaceBook, and returned by lookupBookByIsbn. */
public record BookInput(
        @Size(max = 20) String isbn,
        @NotBlank @Size(max = 255) String title,
        String description,
        @Size(max = 150) String publisher,
        Integer publishedYear,
        Long categoryId,
        List<@NotNull @Positive Long> authorIds,
        @Min(0) Integer totalCopies) {

    public static final int DEFAULT_TOTAL_COPIES = 1;

    public BookInput {
        totalCopies = totalCopies == null ? DEFAULT_TOTAL_COPIES : totalCopies;
    }
}