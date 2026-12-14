package ke.ac.kisii.library.adapter.sms;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Logs that an SMS would have been sent. The number is masked and the text is never logged. */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "library.adapters", name = "sms", havingValue = "stub", matchIfMissing = true)
public class StubSmsSender implements SmsSender {

    @Override
    public void send(String phone, String body) {
        String masked = phone.length() > 4 ? "***" + phone.substring(phone.length() - 3) : "***";
        log.info("[stub sms] to={} ({} characters)", masked, body.length());
    }
}