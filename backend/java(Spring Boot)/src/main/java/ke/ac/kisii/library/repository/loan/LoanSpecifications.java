package ke.ac.kisii.library.repository.loan;

import jakarta.persistence.criteria.Predicate;
import ke.ac.kisii.library.entity.loan.Loan;
import ke.ac.kisii.library.enums.LoanStatus;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public final class LoanSpecifications {

    private LoanSpecifications() {
    }

    /**
     * Filters by member and by the status the client sees (D-11):
     * active = not returned and due today or later; overdue = not returned and due before today.
     */
    public static Specification<Loan> matching(Long memberId, LoanStatus status, LocalDate today) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (memberId != null) {
                predicates.add(cb.equal(root.get("memberId"), memberId));
            }
            if (status != null) {
                switch (status) {
                    case RETURNED -> predicates.add(cb.equal(root.get("status"), LoanStatus.RETURNED));
                    case ACTIVE -> {
                        predicates.add(cb.equal(root.get("status"), LoanStatus.ACTIVE));
                        predicates.add(cb.greaterThanOrEqualTo(root.<LocalDate>get("dueDate"), today));
                    }
                    case OVERDUE -> {
                        predicates.add(cb.equal(root.get("status"), LoanStatus.ACTIVE));
                        predicates.add(cb.lessThan(root.<LocalDate>get("dueDate"), today));
                    }
                }
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}