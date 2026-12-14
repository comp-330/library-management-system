package ke.ac.kisii.library.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import ke.ac.kisii.library.enums.NotificationChannel;

public record NotificationInput(
        @NotNull @Positive Long memberId,
        @NotNull NotificationChannel channel,
        @Size(max = 200) String subject,
        @NotBlank String message) {
}