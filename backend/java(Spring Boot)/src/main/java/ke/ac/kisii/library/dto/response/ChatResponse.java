package ke.ac.kisii.library.dto.response;

import java.util.List;

public record ChatResponse(String message, String conversationId, List<String> sources) {
}