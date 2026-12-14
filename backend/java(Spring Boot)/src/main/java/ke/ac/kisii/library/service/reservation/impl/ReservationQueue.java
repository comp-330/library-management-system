package ke.ac.kisii.library.service.reservation.impl;

import ke.ac.kisii.library.config.LibraryClock;
import ke.ac.kisii.library.config.LibraryProperties;
import ke.ac.kisii.library.entity.book.Book;
import ke.ac.kisii.library.entity.reservation.Reservation;
import ke.ac.kisii.library.enums.ReservationStatus;
import ke.ac.kisii.library.event.ReservationReadyEvent;
import ke.ac.kisii.library.repository.book.BookRepository;
import ke.ac.kisii.library.repository.reservation.ReservationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;

/**
 * Hands free copies to the people waiting, oldest reservation first.
 * Every caller already holds the book's row lock, so two requests cannot hand out the same copy.
 */
@Component
@RequiredArgsConstructor
public class ReservationQueue {

    private final ReservationRepository reservations;
    private final BookRepository books;
    private final LibraryProperties properties;
    private final LibraryClock clock;
    private final ApplicationEventPublisher events;

    /** Must run inside the caller's transaction, with the book row already locked. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void promoteNext(Book book) {
        long held = reservations.countByBookIdAndStatus(book.getId(), ReservationStatus.READY);
        if (book.getAvailableCopies() - held <= 0) {
            return;
        }
        reservations.findFirstByBookIdAndStatusOrderByReservedAtAscIdAsc(book.getId(), ReservationStatus.WAITING)
                .ifPresent(next -> {
                    next.setStatus(ReservationStatus.READY);
                    next.setExpiresAt(clock.now().plus(Duration.ofHours(properties.reservationHoldHours())));
                    reservations.save(next);
                    events.publishEvent(new ReservationReadyEvent(
                            next.getId(), next.getMemberId(), next.getBookId(), next.getExpiresAt()));
                });
    }

    /** Releases a READY reservation nobody collected and offers the copy to the next person. */
    @Transactional
    public void expire(Long reservationId, Long bookId) {
        Book book = books.findByIdForUpdate(bookId).orElse(null);
        if (book == null) {
            return;
        }
        // Loaded after the lock, so it reflects anything that changed while we waited.
        Reservation reservation = reservations.findById(reservationId).orElse(null);
        if (reservation == null
                || reservation.getStatus() != ReservationStatus.READY
                || reservation.getExpiresAt() == null
                || reservation.getExpiresAt().isAfter(clock.now())) {
            return;
        }
        reservation.setStatus(ReservationStatus.CANCELLED);
        reservations.save(reservation);
        promoteNext(book);
    }
}