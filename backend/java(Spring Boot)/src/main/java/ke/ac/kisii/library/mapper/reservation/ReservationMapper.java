package ke.ac.kisii.library.mapper.reservation;

import ke.ac.kisii.library.dto.response.ReservationResponse;
import ke.ac.kisii.library.entity.reservation.Reservation;
import org.springframework.stereotype.Service;

@Service
public class ReservationMapper {

    public ReservationResponse toResponse(Reservation reservation) {
        return new ReservationResponse(
                reservation.getId(),
                reservation.getBookId(),
                reservation.getMemberId(),
                reservation.getReservedAt(),
                reservation.getExpiresAt(),
                reservation.getStatus());
    }
}