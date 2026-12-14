package ke.ac.kisii.library.event;

import java.time.Instant;

public record ReservationReadyEvent(Long reservationId, Long memberId, Long bookId, Instant expiresAt) {
}