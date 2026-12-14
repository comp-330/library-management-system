package ke.ac.kisii.library.dto.request;

import jakarta.validation.constraints.Size;

/** The whole body is optional in the contract. M-Pesa receipts are about 10 characters. */
public record FinePayRequest(@Size(max = 50) String mpesaReceipt) {
}