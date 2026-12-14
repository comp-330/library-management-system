package ke.ac.kisii.library.repository.reservation;

import ke.ac.kisii.library.entity.reservation.Reservation;
import ke.ac.kisii.library.enums.ReservationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    Page<Reservation> findByMemberId(Long memberId, Pageable pageable);

    boolean existsByBookIdAndMemberIdAndStatusIn(Long bookId, Long memberId, Collection<ReservationStatus> statuses);

    /** Any open reservation on the book: blocks deleting it. */
    boolean existsByBookIdAndStatusIn(Long bookId, Collection<ReservationStatus> statuses);

    /** Open reservations by someone else: blocks renewing a loan (BOOK_RESERVED). */
    boolean existsByBookIdAndStatusInAndMemberIdNot(Long bookId, Collection<ReservationStatus> statuses, Long memberId);

    /** Copies currently held back for people who reserved them. */
    long countByBookIdAndStatus(Long bookId, ReservationStatus status);

    /** Copies held back for other members: READY reservations of this book, not counting the caller's own. */
    long countByBookIdAndStatusAndMemberIdNot(Long bookId, ReservationStatus status, Long memberId);

    /** The next member in the queue: oldest WAITING reservation first. */
    Optional<Reservation> findFirstByBookIdAndStatusOrderByReservedAtAscIdAsc(Long bookId, ReservationStatus status);

    /** The caller's own READY reservation, fulfilled when they borrow the book. */
    Optional<Reservation> findFirstByBookIdAndMemberIdAndStatus(Long bookId, Long memberId, ReservationStatus status);

    /** For the scheduled job that releases READY reservations nobody collected. */
    List<Reservation> findByStatusAndExpiresAtBefore(ReservationStatus status, Instant cutoff);
}