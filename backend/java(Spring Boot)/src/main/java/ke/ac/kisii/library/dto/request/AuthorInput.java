package ke.ac.kisii.library.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AuthorInput(
        @NotBlank @Size(max = 150) String name,
        String bio) {
}