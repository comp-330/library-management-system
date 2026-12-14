package ke.ac.kisii.library.dto.response;

import ke.ac.kisii.library.enums.LoanStatus;

import java.time.Instant;
import java.time.LocalDate;

/** dueDate is a date (2026-11-01); borrowedAt and returnedAt are date-times. */
public record LoanResponse(
        Long id,
        Long bookId,
        Long memberId,
        Instant borrowedAt,
        LocalDate dueDate,
        Instant returnedAt,
        Integer renewalCount,
        LoanStatus status) {
}