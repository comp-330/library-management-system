package ke.ac.kisii.library.controller.notification;

import jakarta.validation.Valid;
import ke.ac.kisii.library.dto.request.EmailNotificationInput;
import ke.ac.kisii.library.dto.request.NotificationInput;
import ke.ac.kisii.library.dto.request.PageQuery;
import ke.ac.kisii.library.dto.request.SmsNotificationInput;
import ke.ac.kisii.library.dto.response.NotificationResponse;
import ke.ac.kisii.library.dto.response.PagedResponse;
import ke.ac.kisii.library.security.Access;
import ke.ac.kisii.library.security.CurrentUser;
import ke.ac.kisii.library.service.notification.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping
    @PreAuthorize(Access.AUTHENTICATED)
    public PagedResponse<NotificationResponse> listNotifications(@Valid PageQuery pageQuery,
                                                                 @AuthenticationPrincipal CurrentUser caller) {
        return notificationService.listNotifications(pageQuery, caller);
    }

    /** 201: the notification record was created. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(Access.LIBRARIAN)
    public NotificationResponse sendNotification(@Valid @RequestBody NotificationInput input) {
        return notificationService.sendNotification(input);
    }

    /** 202: accepted for asynchronous delivery. */
    @PostMapping("/email")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @PreAuthorize(Access.LIBRARIAN)
    public NotificationResponse sendEmailNotification(@Valid @RequestBody EmailNotificationInput input) {
        return notificationService.sendEmailNotification(input);
    }

    /** 202: accepted for asynchronous delivery. */
    @PostMapping("/sms")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @PreAuthorize(Access.LIBRARIAN)
    public NotificationResponse sendSmsNotification(@Valid @RequestBody SmsNotificationInput input) {
        return notificationService.sendSmsNotification(input);
    }
}