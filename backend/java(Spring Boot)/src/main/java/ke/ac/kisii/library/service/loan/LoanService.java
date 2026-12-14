package ke.ac.kisii.library.service.loan;

import ke.ac.kisii.library.dto.request.LoanInput;
import ke.ac.kisii.library.dto.request.PageQuery;
import ke.ac.kisii.library.dto.response.LoanResponse;
import ke.ac.kisii.library.dto.response.PagedResponse;
import ke.ac.kisii.library.enums.LoanStatus;
import ke.ac.kisii.library.security.CurrentUser;

/**
 * Ownership rules live here. For members the effective memberId is always the
 * caller's own; a librarian may act for any member.
 */
public interface LoanService {

    /** Members: memberId filter is forced to their own id. status is computed on read. */
    PagedResponse<LoanResponse> listLoans(Long memberId, LoanStatus status, PageQuery pageQuery, CurrentUser caller);

    /**
     * Steps and failures follow Section 8.1 of the design document: 404 (book or member),
     * 409 (inactive member, unpaid fines, loan limit, no copies).
     */
    LoanResponse borrowBook(LoanInput input, CurrentUser caller);

    /** getLoan documents 403, so a non-owner member gets ForbiddenException (403). */
    LoanResponse getLoan(Long loanId, CurrentUser caller);

    /** Already returned: ConflictException (409). */
    LoanResponse returnLoan(Long loanId, CurrentUser caller);

    /** Non-owner: NotFoundException (404). Limit reached or book reserved: ConflictException (409). */
    LoanResponse renewLoan(Long loanId, CurrentUser caller);
}