package ke.ac.kisii.library.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.math.BigDecimal;
import java.time.ZoneId;

/** Binds the library.* block of application.yml (design decision D-09). */
@ConfigurationProperties(prefix = "library")
public record LibraryProperties(
        @DefaultValue("Africa/Nairobi") ZoneId timeZone,
        @DefaultValue("14") int loanPeriodDays,
        @DefaultValue("7") int renewalPeriodDays,
        @DefaultValue("2") int maxRenewals,
        @DefaultValue("5") int maxConcurrentLoans,
        @DefaultValue("10.00") BigDecimal dailyFineRate,
        @DefaultValue("48") int reservationHoldHours) {
}