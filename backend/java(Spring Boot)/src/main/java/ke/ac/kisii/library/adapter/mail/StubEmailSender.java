package ke.ac.kisii.library.adapter.mail;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Logs that an email would have been sent. The recipient is masked and the text is never logged. */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "library.adapters", name = "mail", havingValue = "stub", matchIfMissing = true)
public class StubEmailSender implements EmailSender {

    @Override
    public void send(String toEmail, String subject, String body) {
        int at = toEmail.indexOf('@');
        String masked = at > 1 ? toEmail.charAt(0) + "***" + toEmail.substring(at) : "***";
        log.info("[stub email] to={} ({} characters)", masked, body.length());
    }
}