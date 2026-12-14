package ke.ac.kisii.library.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/** Query parameters of GET /ai/forecast/demand. horizonDays defaults to 30. */
public record ForecastQuery(
        @Min(value = 1, message = "categoryId must be at least 1") Long categoryId,
        @Min(value = 1, message = "horizonDays must be at least 1")
        @Max(value = 365, message = "horizonDays must be at most 365") Integer horizonDays) {

    public static final int DEFAULT_HORIZON_DAYS = 30;

    public ForecastQuery {
        horizonDays = horizonDays == null ? DEFAULT_HORIZON_DAYS : horizonDays;
    }
}
