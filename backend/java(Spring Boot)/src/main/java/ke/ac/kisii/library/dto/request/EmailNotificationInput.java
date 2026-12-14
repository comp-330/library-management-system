package ke.ac.kisii.library.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record EmailNotificationInput(
        @NotNull @Positive Long memberId,
        @NotBlank @Size(max = 200) String subject,
        @NotBlank String message) {
}