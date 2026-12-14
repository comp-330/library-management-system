package ke.ac.kisii.library.service.reservation.impl;

import ke.ac.kisii.library.config.LibraryClock;
import ke.ac.kisii.library.entity.reservation.Reservation;
import ke.ac.kisii.library.enums.ReservationStatus;
import ke.ac.kisii.library.repository.reservation.ReservationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/** Runs once a minute by default. Each reservation is handled in its own transaction. */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReservationExpiryJob {

    private final ReservationRepository reservations;
    private final ReservationQueue queue;
    private final LibraryClock clock;

    @Scheduled(fixedDelayString = "${library.reservation-expiry-check-ms:60000}")
    public void releaseExpiredReservations() {
        List<Reservation> expired = reservations.findByStatusAndExpiresAtBefore(
                ReservationStatus.READY, clock.now());
        for (Reservation reservation : expired) {
            try {
                queue.expire(reservation.getId(), reservation.getBookId());
            } catch (RuntimeException ex) {
                log.error("Could not expire reservation {}", reservation.getId(), ex);
            }
        }
    }
}