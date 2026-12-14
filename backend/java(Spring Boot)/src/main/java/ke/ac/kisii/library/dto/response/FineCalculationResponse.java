package ke.ac.kisii.library.dto.response;

import java.math.BigDecimal;

public record FineCalculationResponse(Long loanId, Integer daysOverdue, BigDecimal amount) {
}