package ke.ac.kisii.library.service.reservation;

import ke.ac.kisii.library.dto.request.PageQuery;
import ke.ac.kisii.library.dto.request.ReservationInput;
import ke.ac.kisii.library.dto.response.PagedResponse;
import ke.ac.kisii.library.dto.response.ReservationResponse;
import ke.ac.kisii.library.security.CurrentUser;

public interface ReservationService {

    /** Members see only their own reservations (decision D-08). */
    PagedResponse<ReservationResponse> listReservations(PageQuery pageQuery, CurrentUser caller);

    /** Duplicate active reservation or book already on loan to the member: ConflictException (409). */
    ReservationResponse createReservation(ReservationInput input, CurrentUser caller);

    /** Non-owner: NotFoundException (404), since 403 is not documented. */
    ReservationResponse getReservation(Long reservationId, CurrentUser caller);

    /** Sets the status to cancelled. Non-owner: NotFoundException (404). */
    void cancelReservation(Long reservationId, CurrentUser caller);
}