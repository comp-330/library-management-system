package ke.ac.kisii.library.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

import java.util.Optional;

/**
 * Partial update. For every field, null means "not sent, leave unchanged".
 *
 * categoryId is nullable in the contract, so a client may send an explicit
 * null to clear the category. A record cannot tell "absent" from "null", so
 * the field is an Optional: null = absent (no change), Optional.empty() =
 * explicit null (clear the category), Optional.of(id) = set the category.
 */
public record BookPatch(
        @Size(min = 1, max = 255) String title,
        String description,
        @Size(max = 150) String publisher,
        Integer publishedYear,
        Optional<Long> categoryId,
        @Min(0) Integer totalCopies) {
}