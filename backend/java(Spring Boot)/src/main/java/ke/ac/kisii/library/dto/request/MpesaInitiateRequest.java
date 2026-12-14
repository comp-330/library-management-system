package ke.ac.kisii.library.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

/**
 * Accepts the contract's 254700000000 form as well as 0700000000 and +254700000000
 * (member phones are stored in the 07... form). PaymentService normalizes to 254...
 */
public record MpesaInitiateRequest(
        @NotNull @Positive Long fineId,
        @NotBlank
        @Pattern(regexp = "^(?:\\+?254|0)[17]\\d{8}$", message = "phone must be a valid Kenyan mobile number")
        String phone) {
}