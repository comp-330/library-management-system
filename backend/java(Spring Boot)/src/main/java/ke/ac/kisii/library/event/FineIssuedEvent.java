package ke.ac.kisii.library.event;

import java.math.BigDecimal;

public record FineIssuedEvent(Long fineId, Long memberId, BigDecimal amount) {
}