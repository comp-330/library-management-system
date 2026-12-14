package ke.ac.kisii.library.dto.response;

import ke.ac.kisii.library.enums.ReservationStatus;

import java.time.Instant;

public record ReservationResponse(
        Long id,
        Long bookId,
        Long memberId,
        Instant reservedAt,
        Instant expiresAt,
        ReservationStatus status) {
}