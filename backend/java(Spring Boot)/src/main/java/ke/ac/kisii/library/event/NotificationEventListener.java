package ke.ac.kisii.library.event;

import ke.ac.kisii.library.enums.NotificationChannel;
import ke.ac.kisii.library.repository.book.BookRepository;
import ke.ac.kisii.library.service.notification.impl.NotificationDispatcher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/** Runs after the publishing transaction commits, on a background thread. Failures are logged, never thrown. */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationEventListener {

    private final NotificationDispatcher dispatcher;
    private final BookRepository books;

    @Async
    @TransactionalEventListener
    public void onNotificationQueued(NotificationQueuedEvent event) {
        try {
            dispatcher.deliver(event.notificationId());
        } catch (RuntimeException ex) {
            log.error("Could not deliver notification {}", event.notificationId(), ex);
        }
    }

    @Async
    @TransactionalEventListener
    public void onFineIssued(FineIssuedEvent event) {
        try {
            dispatcher.createAndDeliver(event.memberId(), NotificationChannel.EMAIL,
                    "A library fine has been issued",
                    "A late-return fine of KES " + event.amount().toPlainString()
                            + " has been added to your account. Unpaid fines block new borrowing."
                            + " Please pay at the library desk or by M-Pesa.");
        } catch (RuntimeException ex) {
            log.error("Could not notify member about fine {}", event.fineId(), ex);
        }
    }

    @Async
    @TransactionalEventListener
    public void onReservationReady(ReservationReadyEvent event) {
        try {
            String title = books.findById(event.bookId()).map(book -> book.getTitle()).orElse("your reserved book");
            dispatcher.createAndDeliver(event.memberId(), NotificationChannel.EMAIL,
                    "Your reserved book is ready",
                    "\"" + title + "\" is ready for you to borrow. It is held for you until "
                            + event.expiresAt() + " (UTC).");
        } catch (RuntimeException ex) {
            log.error("Could not notify member about reservation {}", event.reservationId(), ex);
        }
    }
}