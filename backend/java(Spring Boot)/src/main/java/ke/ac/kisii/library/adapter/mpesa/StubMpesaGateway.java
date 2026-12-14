package ke.ac.kisii.library.adapter.mpesa;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

/** Pretends the push succeeded. Swap for a Daraja sandbox client later. */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "library.adapters", name = "mpesa", havingValue = "stub", matchIfMissing = true)
public class StubMpesaGateway implements MpesaGateway {

    @Override
    public String initiateStkPush(String phone, BigDecimal amount, String accountReference) {
        String id = "ws_CO_STUB_" + UUID.randomUUID().toString().replace("-", "");
        log.info("[stub mpesa] push for {} created as {}", accountReference, id);
        return id;
    }
}