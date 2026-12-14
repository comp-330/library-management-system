package ke.ac.kisii.library.service.external.impl;

import ke.ac.kisii.library.adapter.mpesa.MpesaGateway;
import ke.ac.kisii.library.dto.request.MpesaInitiateRequest;
import ke.ac.kisii.library.dto.response.MpesaInitiateResponse;
import ke.ac.kisii.library.entity.fine.Fine;
import ke.ac.kisii.library.enums.FineStatus;
import ke.ac.kisii.library.exception.BadRequestException;
import ke.ac.kisii.library.repository.fine.FineRepository;
import ke.ac.kisii.library.security.CurrentUser;
import ke.ac.kisii.library.service.external.PaymentService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PaymentServiceImpl implements PaymentService {

    private static final String CANNOT_PAY = "The fine does not exist or cannot be paid";

    private final FineRepository fines;
    private final MpesaGateway gateway;

    @Override
    @Transactional(readOnly = true)
    public MpesaInitiateResponse initiateMpesaPayment(MpesaInitiateRequest request, CurrentUser caller) {
        // One message for unknown, already paid and someone else's fine (D-13): it reveals nothing about other members.
        Fine fine = fines.findById(request.fineId())
                .filter(found -> found.getStatus() == FineStatus.UNPAID)
                .filter(found -> caller.canAccessMember(found.getMemberId()))
                .orElseThrow(() -> new BadRequestException(CANNOT_PAY));
        String checkoutRequestId = gateway.initiateStkPush(
                normalizePhone(request.phone()), fine.getAmount(), "FINE-" + fine.getId());
        return new MpesaInitiateResponse(checkoutRequestId);
    }

    /** 0700000000, +254700000000 and 254700000000 all become 254700000000. */
    static String normalizePhone(String phone) {
        String digits = phone.startsWith("+") ? phone.substring(1) : phone;
        return digits.startsWith("0") ? "254" + digits.substring(1) : digits;
    }
}