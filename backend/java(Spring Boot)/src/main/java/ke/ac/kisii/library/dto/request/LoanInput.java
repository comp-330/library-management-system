package ke.ac.kisii.library.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record LoanInput(
        @NotNull @Positive Long bookId,
        @NotNull @Positive Long memberId) {
}