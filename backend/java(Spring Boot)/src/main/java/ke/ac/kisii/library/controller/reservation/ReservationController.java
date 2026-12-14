package ke.ac.kisii.library.controller.reservation;

import jakarta.validation.Valid;
import ke.ac.kisii.library.dto.request.PageQuery;
import ke.ac.kisii.library.dto.request.ReservationInput;
import ke.ac.kisii.library.dto.response.PagedResponse;
import ke.ac.kisii.library.dto.response.ReservationResponse;
import ke.ac.kisii.library.security.Access;
import ke.ac.kisii.library.security.CurrentUser;
import ke.ac.kisii.library.service.reservation.ReservationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/reservations")
@RequiredArgsConstructor
@PreAuthorize(Access.AUTHENTICATED)
public class ReservationController {

    private final ReservationService reservationService;

    @GetMapping
    public PagedResponse<ReservationResponse> listReservations(@Valid PageQuery pageQuery,
                                                               @AuthenticationPrincipal CurrentUser caller) {
        return reservationService.listReservations(pageQuery, caller);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ReservationResponse createReservation(@Valid @RequestBody ReservationInput input,
                                                 @AuthenticationPrincipal CurrentUser caller) {
        return reservationService.createReservation(input, caller);
    }

    @GetMapping("/{reservationId}")
    public ReservationResponse getReservation(@PathVariable Long reservationId,
                                              @AuthenticationPrincipal CurrentUser caller) {
        return reservationService.getReservation(reservationId, caller);
    }

    @DeleteMapping("/{reservationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancelReservation(@PathVariable Long reservationId,
                                  @AuthenticationPrincipal CurrentUser caller) {
        reservationService.cancelReservation(reservationId, caller);
    }
}