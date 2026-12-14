package ke.ac.kisii.library.dto.response;

import ke.ac.kisii.library.enums.FineReason;
import ke.ac.kisii.library.enums.FineStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record FineResponse(
        Long id,
        Long loanId,
        Long memberId,
        BigDecimal amount,
        FineReason reason,
        FineStatus status,
        Instant issuedAt,
        Instant paidAt,
        String mpesaReceipt) {
}