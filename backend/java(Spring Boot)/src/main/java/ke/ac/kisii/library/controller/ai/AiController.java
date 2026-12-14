package ke.ac.kisii.library.controller.ai;

import jakarta.validation.Valid;
import ke.ac.kisii.library.dto.request.CategorizeRequest;
import ke.ac.kisii.library.dto.request.ChatRequest;
import ke.ac.kisii.library.dto.request.ForecastQuery;
import ke.ac.kisii.library.dto.response.BookResponse;
import ke.ac.kisii.library.dto.response.CategorizeResponse;
import ke.ac.kisii.library.dto.response.ChatResponse;
import ke.ac.kisii.library.dto.response.DemandForecastResponse;
import ke.ac.kisii.library.security.Access;
import ke.ac.kisii.library.security.CurrentUser;
import ke.ac.kisii.library.service.ai.AiService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** All AI output is advisory: nothing here changes inventory, categories or accounts. */
@RestController
@RequestMapping("/ai")
@RequiredArgsConstructor
public class AiController {

    private final AiService aiService;

    @GetMapping("/recommendations/{memberId}")
    @PreAuthorize(Access.AUTHENTICATED)
    public List<BookResponse> getBookRecommendations(@PathVariable Long memberId,
                                                     @AuthenticationPrincipal CurrentUser caller) {
        return aiService.getBookRecommendations(memberId, caller);
    }

    @GetMapping("/search")
    @PreAuthorize(Access.AUTHENTICATED)
    public List<BookResponse> searchBooks(@RequestParam String q) {
        return aiService.searchBooks(q);
    }

    @GetMapping("/forecast/demand")
    @PreAuthorize(Access.LIBRARIAN)
    public List<DemandForecastResponse> forecastBookDemand(@Valid ForecastQuery query) {
        return aiService.forecastBookDemand(query);
    }

    @PostMapping("/categorize")
    @PreAuthorize(Access.LIBRARIAN)
    public CategorizeResponse suggestBookCategories(@Valid @RequestBody CategorizeRequest request) {
        return aiService.suggestBookCategories(request);
    }

    @PostMapping("/chat")
    @PreAuthorize(Access.AUTHENTICATED)
    public ChatResponse chatWithLibraryAssistant(@Valid @RequestBody ChatRequest request,
                                                 @AuthenticationPrincipal CurrentUser caller) {
        return aiService.chatWithLibraryAssistant(request, caller);
    }
}