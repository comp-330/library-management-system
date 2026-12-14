package ke.ac.kisii.library.dto.response;

import java.util.List;

public record CategorizeResponse(List<CategorySuggestion> suggestions) {
}