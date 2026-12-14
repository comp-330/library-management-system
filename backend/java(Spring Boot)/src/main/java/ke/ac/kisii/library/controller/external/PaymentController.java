package ke.ac.kisii.library.controller.external;

import jakarta.validation.Valid;
import ke.ac.kisii.library.dto.request.MpesaInitiateRequest;
import ke.ac.kisii.library.dto.response.MpesaInitiateResponse;
import ke.ac.kisii.library.security.Access;
import ke.ac.kisii.library.security.CurrentUser;
import ke.ac.kisii.library.service.external.PaymentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    /** 202: the payment prompt was sent to the member's phone. */
    @PostMapping("/mpesa/initiate")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @PreAuthorize(Access.AUTHENTICATED)
    public MpesaInitiateResponse initiateMpesaPayment(@Valid @RequestBody MpesaInitiateRequest request,
                                                      @AuthenticationPrincipal CurrentUser caller) {
        return paymentService.initiateMpesaPayment(request, caller);
    }
}