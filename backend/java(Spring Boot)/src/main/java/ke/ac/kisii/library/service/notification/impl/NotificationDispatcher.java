package ke.ac.kisii.library.service.notification.impl;

import ke.ac.kisii.library.adapter.mail.EmailSender;
import ke.ac.kisii.library.adapter.sms.SmsSender;
import ke.ac.kisii.library.config.LibraryClock;
import ke.ac.kisii.library.entity.member.Member;
import ke.ac.kisii.library.entity.notification.Notification;
import ke.ac.kisii.library.enums.NotificationChannel;
import ke.ac.kisii.library.enums.NotificationStatus;
import ke.ac.kisii.library.repository.member.MemberRepository;
import ke.ac.kisii.library.repository.notification.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Delivers a stored notification through the email or SMS adapter and records the outcome. */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationDispatcher {

    private static final String DEFAULT_SUBJECT = "Message from Kisii University Library";

    private final NotificationRepository notifications;
    private final MemberRepository members;
    private final EmailSender emailSender;
    private final SmsSender smsSender;
    private final LibraryClock clock;

    /** For notifications the system creates itself (fines, reservations). */
    @Transactional
    public void createAndDeliver(Long memberId, NotificationChannel channel, String subject, String message) {
        Notification notification = new Notification();
        notification.setMemberId(memberId);
        notification.setChannel(channel);
        notification.setSubject(subject);
        notification.setMessage(message);
        notifications.save(notification);
        attemptDelivery(notification);
    }

    /** For notifications already stored as PENDING by the API. */
    @Transactional
    public void deliver(Long notificationId) {
        notifications.findById(notificationId).ifPresent(this::attemptDelivery);
    }

    private void attemptDelivery(Notification notification) {
        if (notification.getStatus() != NotificationStatus.PENDING) {
            return;
        }
        try {
            Member member = members.findById(notification.getMemberId())
                    .orElseThrow(() -> new IllegalStateException("member no longer exists"));
            switch (notification.getChannel()) {
                case EMAIL -> emailSender.send(member.getEmail(),
                        notification.getSubject() != null ? notification.getSubject() : DEFAULT_SUBJECT,
                        notification.getMessage());
                case SMS -> {
                    if (member.getPhone() == null || member.getPhone().isBlank()) {
                        throw new IllegalStateException("member has no phone number");
                    }
                    smsSender.send(member.getPhone(), notification.getMessage());
                }
            }
            notification.setStatus(NotificationStatus.SENT);
            notification.setSentAt(clock.now());
        } catch (RuntimeException ex) {
            log.warn("Notification {} failed: {}", notification.getId(), ex.getClass().getSimpleName());
            notification.setStatus(NotificationStatus.FAILED);
        }
    }
}