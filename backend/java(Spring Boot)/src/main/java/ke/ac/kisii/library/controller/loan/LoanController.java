package ke.ac.kisii.library.controller.loan;

import jakarta.validation.Valid;
import ke.ac.kisii.library.dto.request.LoanInput;
import ke.ac.kisii.library.dto.request.PageQuery;
import ke.ac.kisii.library.dto.response.LoanResponse;
import ke.ac.kisii.library.dto.response.PagedResponse;
import ke.ac.kisii.library.enums.LoanStatus;
import ke.ac.kisii.library.security.Access;
import ke.ac.kisii.library.security.CurrentUser;
import ke.ac.kisii.library.service.loan.LoanService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Ownership is enforced in LoanService using the CurrentUser: members only see
 * their own loans, librarians see all.
 */
@RestController
@RequestMapping("/loans")
@RequiredArgsConstructor
@PreAuthorize(Access.AUTHENTICATED)
public class LoanController {

    private final LoanService loanService;

    @GetMapping
    public PagedResponse<LoanResponse> listLoans(@RequestParam(required = false) Long memberId,
                                                 @RequestParam(required = false) LoanStatus status,
                                                 @Valid PageQuery pageQuery,
                                                 @AuthenticationPrincipal CurrentUser caller) {
        return loanService.listLoans(memberId, status, pageQuery, caller);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LoanResponse borrowBook(@Valid @RequestBody LoanInput input,
                                   @AuthenticationPrincipal CurrentUser caller) {
        return loanService.borrowBook(input, caller);
    }

    @GetMapping("/{loanId}")
    public LoanResponse getLoan(@PathVariable Long loanId,
                                @AuthenticationPrincipal CurrentUser caller) {
        return loanService.getLoan(loanId, caller);
    }

    @PostMapping("/{loanId}/return")
    public LoanResponse returnLoan(@PathVariable Long loanId,
                                   @AuthenticationPrincipal CurrentUser caller) {
        return loanService.returnLoan(loanId, caller);
    }

    @PostMapping("/{loanId}/renew")
    public LoanResponse renewLoan(@PathVariable Long loanId,
                                  @AuthenticationPrincipal CurrentUser caller) {
        return loanService.renewLoan(loanId, caller);
    }
}