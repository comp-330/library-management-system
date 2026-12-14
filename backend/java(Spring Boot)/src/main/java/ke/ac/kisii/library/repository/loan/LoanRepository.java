package ke.ac.kisii.library.repository.loan;

import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import ke.ac.kisii.library.entity.loan.Loan;
import ke.ac.kisii.library.enums.LoanStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface LoanRepository extends JpaRepository<Loan, Long>, JpaSpecificationExecutor<Loan> {

    long countByMemberIdAndStatus(Long memberId, LoanStatus status);

    boolean existsByMemberIdAndBookIdAndStatus(Long memberId, Long bookId, LoanStatus status);

    /** True while any copy of the book is out: blocks deleting the book (BOOK_IN_USE). */
    boolean existsByBookIdAndStatus(Long bookId, LoanStatus status);

    /** Row lock for return and renew, so two requests cannot return the same loan twice. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "5000"))
    @Query("select l from Loan l where l.id = :id")
    Optional<Loan> findByIdForUpdate(@Param("id") Long id);

    /** Every book the member has ever borrowed (used by recommendations). */
    @Query("select l.bookId from Loan l where l.memberId = :memberId")
    List<Long> findBookIdsByMemberId(@Param("memberId") Long memberId);

    /** Most-borrowed books since a point in time, most popular first (used by recommendations and forecasts). */
    @Query("""
            select l.bookId as bookId, count(l) as loanCount
            from Loan l
            where l.borrowedAt >= :since
            group by l.bookId
            order by count(l) desc
            """)
    List<BookLoanCount> countLoansSince(@Param("since") Instant since);

    @Query("""
            select l.bookId as bookId, count(l) as loanCount
            from Loan l
            where l.borrowedAt >= :since
              and l.bookId in (select b.id from Book b where b.categoryId = :categoryId)
            group by l.bookId
            order by count(l) desc
            """)
    List<BookLoanCount> countLoansSinceInCategory(@Param("since") Instant since,
                                                  @Param("categoryId") Long categoryId);
}