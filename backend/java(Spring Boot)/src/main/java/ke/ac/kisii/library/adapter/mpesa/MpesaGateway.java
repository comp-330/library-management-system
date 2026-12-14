package ke.ac.kisii.library.adapter.mpesa;

import java.math.BigDecimal;

public interface MpesaGateway {

    /**
     * Starts an STK push to the phone (format 2547XXXXXXXX) and returns the checkoutRequestId.
     * Throws ServiceUnavailableException if the provider cannot be reached.
     */
    String initiateStkPush(String phone, BigDecimal amount, String accountReference);
}