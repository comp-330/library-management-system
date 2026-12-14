package ke.ac.kisii.library.service.fine.impl;

import ke.ac.kisii.library.config.LibraryClock;
import ke.ac.kisii.library.config.LibraryProperties;
import ke.ac.kisii.library.entity.loan.Loan;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** The one place that decides how many days late a loan is and what that costs (D-10, D-11). */
@Component
@RequiredArgsConstructor
public class FineCalculator {

    private final LibraryProperties properties;
    private final LibraryClock clock;

    /** Days between the due date and the return date (or today if still out). Never negative. */
    public int daysOverdue(Loan loan) {
        LocalDate asOf = loan.getReturnedAt() != null
                ? clock.toLocalDate(loan.getReturnedAt())
                : clock.today();
        return (int) Math.max(0, ChronoUnit.DAYS.between(loan.getDueDate(), asOf));
    }

    public BigDecimal amountFor(int daysOverdue) {
        return properties.dailyFineRate()
                .multiply(BigDecimal.valueOf(daysOverdue))
                .setScale(2, RoundingMode.HALF_UP);
    }
}