package ke.ac.kisii.library.dto.response;

import java.time.LocalDate;

public record DemandForecastResponse(
        Long bookId,
        LocalDate forecastPeriod,
        Double estimatedLoans,
        Double confidence) {
}