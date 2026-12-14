package ke.ac.kisii.library.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CategoryInput(
        @NotBlank @Size(max = 100) String name,
        String description) {
}