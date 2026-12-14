package ke.ac.kisii.library.mapper.loan;

import ke.ac.kisii.library.config.LibraryClock;
import ke.ac.kisii.library.dto.response.LoanResponse;
import ke.ac.kisii.library.entity.loan.Loan;
import ke.ac.kisii.library.enums.LoanStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class LoanMapper {

    private final LibraryClock clock;

    public LoanResponse toResponse(Loan loan) {
        return new LoanResponse(
                loan.getId(),
                loan.getBookId(),
                loan.getMemberId(),
                loan.getBorrowedAt(),
                loan.getDueDate(),
                loan.getReturnedAt(),
                loan.getRenewalCount(),
                effectiveStatus(loan));
    }

    /** An unreturned loan is overdue from the day after its due date (D-11). */
    public LoanStatus effectiveStatus(Loan loan) {
        if (loan.getStatus() == LoanStatus.ACTIVE && loan.getDueDate().isBefore(clock.today())) {
            return LoanStatus.OVERDUE;
        }
        return loan.getStatus();
    }
}