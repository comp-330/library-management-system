package ke.ac.kisii.library.dto.response;

import ke.ac.kisii.library.enums.NotificationChannel;
import ke.ac.kisii.library.enums.NotificationStatus;

import java.time.Instant;

public record NotificationResponse(
        Long id,
        Long memberId,
        NotificationChannel channel,
        String subject,
        String message,
        NotificationStatus status,
        Instant sentAt) {
}