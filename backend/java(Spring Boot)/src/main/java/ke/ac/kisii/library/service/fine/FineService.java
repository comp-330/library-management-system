package ke.ac.kisii.library.service.fine;

import ke.ac.kisii.library.dto.request.FineCalculateRequest;
import ke.ac.kisii.library.dto.request.FinePayRequest;
import ke.ac.kisii.library.dto.request.PageQuery;
import ke.ac.kisii.library.dto.response.FineCalculationResponse;
import ke.ac.kisii.library.dto.response.FineResponse;
import ke.ac.kisii.library.dto.response.PagedResponse;
import ke.ac.kisii.library.enums.FineStatus;
import ke.ac.kisii.library.security.CurrentUser;

public interface FineService {

    /** Members see only their own fines. */
    PagedResponse<FineResponse> listFines(FineStatus status, PageQuery pageQuery, CurrentUser caller);

    /** Non-owner: NotFoundException (404), since 403 is not documented. */
    FineResponse getFine(Long fineId, CurrentUser caller);

    /** Read-only. Returns amount 0 when the loan is not overdue. Does not create a fine. */
    FineCalculationResponse calculateFine(FineCalculateRequest request, CurrentUser caller);

    /**
     * request may be null (the body is optional). Already paid: ConflictException (409).
     * Non-owner: NotFoundException (404).
     */
    FineResponse payFine(Long fineId, FinePayRequest request, CurrentUser caller);
}