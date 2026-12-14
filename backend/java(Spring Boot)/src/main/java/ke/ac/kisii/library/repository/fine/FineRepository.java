package ke.ac.kisii.library.repository.fine;

import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import ke.ac.kisii.library.entity.fine.Fine;
import ke.ac.kisii.library.enums.FineReason;
import ke.ac.kisii.library.enums.FineStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface FineRepository extends JpaRepository<Fine, Long> {

    Page<Fine> findByMemberId(Long memberId, Pageable pageable);

    Page<Fine> findByStatus(FineStatus status, Pageable pageable);

    Page<Fine> findByMemberIdAndStatus(Long memberId, FineStatus status, Pageable pageable);

    /** A member with any unpaid fine cannot borrow (UNPAID_FINES). */
    boolean existsByMemberIdAndStatus(Long memberId, FineStatus status);

    boolean existsByLoanIdAndReason(Long loanId, FineReason reason);

    Optional<Fine> findFirstByLoanIdAndReason(Long loanId, FineReason reason);

    /** Row lock for payment, so a fine cannot be paid twice. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "5000"))
    @Query("select f from Fine f where f.id = :id")
    Optional<Fine> findByIdForUpdate(@Param("id") Long id);
}