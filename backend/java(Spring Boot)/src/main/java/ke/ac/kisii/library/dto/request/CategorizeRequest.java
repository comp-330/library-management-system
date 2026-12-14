package ke.ac.kisii.library.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CategorizeRequest(
        @NotBlank @Size(max = 255) String title,
        String description,
        String publisher,
        List<String> authorNames) {
}