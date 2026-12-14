package ke.ac.kisii.library.service.notification;

import ke.ac.kisii.library.dto.request.EmailNotificationInput;
import ke.ac.kisii.library.dto.request.NotificationInput;
import ke.ac.kisii.library.dto.request.PageQuery;
import ke.ac.kisii.library.dto.request.SmsNotificationInput;
import ke.ac.kisii.library.dto.response.NotificationResponse;
import ke.ac.kisii.library.dto.response.PagedResponse;
import ke.ac.kisii.library.security.CurrentUser;

public interface NotificationService {

    /** Members see only their own notifications. */
    PagedResponse<NotificationResponse> listNotifications(PageQuery pageQuery, CurrentUser caller);

    /** Unknown member: BadRequestException (400), since 404 is not documented here. */
    NotificationResponse sendNotification(NotificationInput input);

    /** Unknown member: NotFoundException (404). Provider unavailable: ServiceUnavailableException (503). */
    NotificationResponse sendEmailNotification(EmailNotificationInput input);

    /** The server sets channel = sms. Same failures as email. */
    NotificationResponse sendSmsNotification(SmsNotificationInput input);
}