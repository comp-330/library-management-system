package ke.ac.kisii.library.service.external;

import ke.ac.kisii.library.dto.request.MpesaInitiateRequest;
import ke.ac.kisii.library.dto.response.MpesaInitiateResponse;
import ke.ac.kisii.library.security.CurrentUser;

public interface PaymentService {

    /**
     * Unknown, already-paid or someone else's fine: BadRequestException (400), since the
     * contract documents no 404 or 409 here (decision D-13). Normalizes the phone to 254...
     */
    MpesaInitiateResponse initiateMpesaPayment(MpesaInitiateRequest request, CurrentUser caller);
}