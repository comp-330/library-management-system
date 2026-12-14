package ke.ac.kisii.library.controller.fine;

import jakarta.validation.Valid;
import ke.ac.kisii.library.dto.request.FineCalculateRequest;
import ke.ac.kisii.library.dto.request.FinePayRequest;
import ke.ac.kisii.library.dto.request.PageQuery;
import ke.ac.kisii.library.dto.response.FineCalculationResponse;
import ke.ac.kisii.library.dto.response.FineResponse;
import ke.ac.kisii.library.dto.response.PagedResponse;
import ke.ac.kisii.library.enums.FineStatus;
import ke.ac.kisii.library.security.Access;
import ke.ac.kisii.library.security.CurrentUser;
import ke.ac.kisii.library.service.fine.FineService;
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

@RestController
@RequestMapping("/fines")
@RequiredArgsConstructor
@PreAuthorize(Access.AUTHENTICATED)
public class FineController {

    private final FineService fineService;

    @GetMapping
    public PagedResponse<FineResponse> listFines(@RequestParam(required = false) FineStatus status,
                                                 @Valid PageQuery pageQuery,
                                                 @AuthenticationPrincipal CurrentUser caller) {
        return fineService.listFines(status, pageQuery, caller);
    }

    @GetMapping("/{fineId}")
    public FineResponse getFine(@PathVariable Long fineId,
                                @AuthenticationPrincipal CurrentUser caller) {
        return fineService.getFine(fineId, caller);
    }

    @PostMapping("/calculate")
    public FineCalculationResponse calculateFine(@Valid @RequestBody FineCalculateRequest request,
                                                 @AuthenticationPrincipal CurrentUser caller) {
        return fineService.calculateFine(request, caller);
    }

    /** The request body is optional: the contract does not mark it required. */
    @PostMapping("/{fineId}/pay")
    public FineResponse payFine(@PathVariable Long fineId,
                                @Valid @RequestBody(required = false) FinePayRequest request,
                                @AuthenticationPrincipal CurrentUser caller) {
        return fineService.payFine(fineId, request, caller);
    }
}