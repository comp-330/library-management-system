package ke.ac.kisii.library.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record FineCalculateRequest(@NotNull @Positive Long loanId) {
}