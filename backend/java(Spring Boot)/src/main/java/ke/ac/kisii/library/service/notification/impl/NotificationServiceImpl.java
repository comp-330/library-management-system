package ke.ac.kisii.library.service.notification.impl;

import ke.ac.kisii.library.adapter.mail.EmailSender;
import ke.ac.kisii.library.adapter.sms.SmsSender;
import ke.ac.kisii.library.dto.request.EmailNotificationInput;
import ke.ac.kisii.library.dto.request.NotificationInput;
import ke.ac.kisii.library.dto.request.PageQuery;
import ke.ac.kisii.library.dto.request.SmsNotificationInput;
import ke.ac.kisii.library.dto.response.NotificationResponse;
import ke.ac.kisii.library.dto.response.PagedResponse;
import ke.ac.kisii.library.entity.member.Member;
import ke.ac.kisii.library.enums.NotificationChannel;
import ke.ac.kisii.library.event.NotificationQueuedEvent;
import ke.ac.kisii.library.exception.BadRequestException;
import ke.ac.kisii.library.exception.NotFoundException;
import ke.ac.kisii.library.exception.ServiceUnavailableException;
import ke.ac.kisii.library.mapper.notification.NotificationMapper;
import ke.ac.kisii.library.repository.member.MemberRepository;
import ke.ac.kisii.library.repository.notification.NotificationRepository;
import ke.ac.kisii.library.security.CurrentUser;
import ke.ac.kisii.library.service.notification.NotificationService;
import ke.ac.kisii.library.util.Paging;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Notifications are stored as PENDING and delivered after the transaction commits (NotificationEventListener),
 * so the response means "accepted for processing" exactly as the contract describes.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NotificationServiceImpl implements NotificationService {

    private final NotificationRepository notifications;
    private final MemberRepository members;
    private final NotificationMapper mapper;
    private final EmailSender emailSender;
    private final SmsSender smsSender;
    private final ApplicationEventPublisher events;

    @Override
    public PagedResponse<NotificationResponse> listNotifications(PageQuery pageQuery, CurrentUser caller) {
        var pageable = Paging.of(pageQuery, Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        var page = caller.isLibrarian()
                ? notifications.findAll(pageable)
                : notifications.findByMemberId(caller.memberId(), pageable);
        return Paging.toResponse(page, pageQuery, mapper::toResponse);
    }

    @Override
    @Transactional
    public NotificationResponse sendNotification(NotificationInput input) {
        // sendNotification documents 400 but not 404, so an unknown member is a bad request.
        Member member = members.findById(input.memberId())
                .orElseThrow(() -> new BadRequestException("memberId " + input.memberId() + " does not exist"));
        if (input.channel() == NotificationChannel.SMS && !hasPhone(member)) {
            throw new BadRequestException("The member has no phone number for SMS");
        }
        return queue(input);
    }

    @Override
    @Transactional
    public NotificationResponse sendEmailNotification(EmailNotificationInput input) {
        members.findById(input.memberId()).orElseThrow(() -> NotFoundException.of("Member", input.memberId()));
        if (!emailSender.isAvailable()) {
            throw new ServiceUnavailableException("Email delivery is temporarily unavailable");
        }
        return queue(new NotificationInput(input.memberId(), NotificationChannel.EMAIL,
                input.subject(), input.message()));
    }

    @Override
    @Transactional
    public NotificationResponse sendSmsNotification(SmsNotificationInput input) {
        Member member = members.findById(input.memberId())
                .orElseThrow(() -> NotFoundException.of("Member", input.memberId()));
        if (!hasPhone(member)) {
            throw new BadRequestException("The member has no phone number for SMS");
        }
        if (!smsSender.isAvailable()) {
            throw new ServiceUnavailableException("SMS delivery is temporarily unavailable");
        }
        return queue(new NotificationInput(input.memberId(), NotificationChannel.SMS, null, input.message()));
    }

    private NotificationResponse queue(NotificationInput input) {
        var notification = notifications.save(mapper.toEntity(input));
        events.publishEvent(new NotificationQueuedEvent(notification.getId()));
        return mapper.toResponse(notification);
    }

    private static boolean hasPhone(Member member) {
        return member.getPhone() != null && !member.getPhone().isBlank();
    }
}