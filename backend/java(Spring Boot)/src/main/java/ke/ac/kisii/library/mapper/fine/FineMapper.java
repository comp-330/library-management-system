package ke.ac.kisii.library.mapper.fine;

import ke.ac.kisii.library.dto.response.FineResponse;
import ke.ac.kisii.library.entity.fine.Fine;
import org.springframework.stereotype.Service;

@Service
public class FineMapper {

    public FineResponse toResponse(Fine fine) {
        return new FineResponse(
                fine.getId(),
                fine.getLoanId(),
                fine.getMemberId(),
                fine.getAmount(),
                fine.getReason(),
                fine.getStatus(),
                fine.getIssuedAt(),
                fine.getPaidAt(),
                fine.getMpesaReceipt());
    }
}