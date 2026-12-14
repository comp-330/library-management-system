package ke.ac.kisii.library.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record SmsNotificationInput(
        @NotNull @Positive Long memberId,
        @NotBlank String message) {
}