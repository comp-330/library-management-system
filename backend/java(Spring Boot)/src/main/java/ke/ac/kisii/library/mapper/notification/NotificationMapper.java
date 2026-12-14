package ke.ac.kisii.library.mapper.notification;

import ke.ac.kisii.library.dto.request.NotificationInput;
import ke.ac.kisii.library.dto.response.NotificationResponse;
import ke.ac.kisii.library.entity.notification.Notification;
import ke.ac.kisii.library.enums.NotificationStatus;
import org.springframework.stereotype.Service;

@Service
public class NotificationMapper {

    public NotificationResponse toResponse(Notification notification) {
        return new NotificationResponse(
                notification.getId(),
                notification.getMemberId(),
                notification.getChannel(),
                notification.getSubject(),
                notification.getMessage(),
                notification.getStatus(),
                notification.getSentAt());
    }

    /** A new notification starts as PENDING until a sender reports the result. */
    public Notification toEntity(NotificationInput input) {
        Notification notification = new Notification();
        notification.setMemberId(input.memberId());
        notification.setChannel(input.channel());
        notification.setSubject(input.subject());
        notification.setMessage(input.message());
        notification.setStatus(NotificationStatus.PENDING);
        return notification;
    }
}