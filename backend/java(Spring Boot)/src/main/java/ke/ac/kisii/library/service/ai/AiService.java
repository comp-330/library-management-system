package ke.ac.kisii.library.service.ai;

import ke.ac.kisii.library.dto.request.CategorizeRequest;
import ke.ac.kisii.library.dto.request.ChatRequest;
import ke.ac.kisii.library.dto.request.ForecastQuery;
import ke.ac.kisii.library.dto.response.BookResponse;
import ke.ac.kisii.library.dto.response.CategorizeResponse;
import ke.ac.kisii.library.dto.response.ChatResponse;
import ke.ac.kisii.library.dto.response.DemandForecastResponse;
import ke.ac.kisii.library.security.CurrentUser;

import java.util.List;

/**
 * All results are advisory. Implementations must never change inventory, apply a
 * category, or perform an account or payment action. Provider failure: ServiceUnavailableException (503).
 */
public interface AiService {

    /** Non-owner member: NotFoundException (404). */
    List<BookResponse> getBookRecommendations(Long memberId, CurrentUser caller);

    /** Blank q: BadRequestException (400). */
    List<BookResponse> searchBooks(String q);

    List<DemandForecastResponse> forecastBookDemand(ForecastQuery query);

    CategorizeResponse suggestBookCategories(CategorizeRequest request);

    ChatResponse chatWithLibraryAssistant(ChatRequest request, CurrentUser caller);
}