package ke.ac.kisii.library.service.fine.impl;

import ke.ac.kisii.library.config.LibraryClock;
import ke.ac.kisii.library.dto.request.FineCalculateRequest;
import ke.ac.kisii.library.dto.request.FinePayRequest;
import ke.ac.kisii.library.dto.request.PageQuery;
import ke.ac.kisii.library.dto.response.FineCalculationResponse;
import ke.ac.kisii.library.dto.response.FineResponse;
import ke.ac.kisii.library.dto.response.PagedResponse;
import ke.ac.kisii.library.entity.fine.Fine;
import ke.ac.kisii.library.entity.loan.Loan;
import ke.ac.kisii.library.enums.FineStatus;
import ke.ac.kisii.library.exception.ConflictException;
import ke.ac.kisii.library.exception.ErrorCode;
import ke.ac.kisii.library.exception.NotFoundException;
import ke.ac.kisii.library.mapper.fine.FineMapper;
import ke.ac.kisii.library.repository.fine.FineRepository;
import ke.ac.kisii.library.repository.loan.LoanRepository;
import ke.ac.kisii.library.security.CurrentUser;
import ke.ac.kisii.library.service.fine.FineService;
import ke.ac.kisii.library.util.Paging;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FineServiceImpl implements FineService {

    private final FineRepository fines;
    private final LoanRepository loans;
    private final FineMapper mapper;
    private final FineCalculator fineCalculator;
    private final LibraryClock clock;

    @Override
    public PagedResponse<FineResponse> listFines(FineStatus status, PageQuery pageQuery, CurrentUser caller) {
        var pageable = Paging.of(pageQuery, Sort.by(Sort.Order.desc("issuedAt"), Sort.Order.desc("id")));
        Page<Fine> page;
        if (caller.isLibrarian()) {
            page = status == null ? fines.findAll(pageable) : fines.findByStatus(status, pageable);
        } else {
            page = status == null
                    ? fines.findByMemberId(caller.memberId(), pageable)
                    : fines.findByMemberIdAndStatus(caller.memberId(), status, pageable);
        }
        return Paging.toResponse(page, pageQuery, mapper::toResponse);
    }

    @Override
    public FineResponse getFine(Long fineId, CurrentUser caller) {
        return fines.findById(fineId)
                .filter(fine -> caller.canAccessMember(fine.getMemberId()))
                .map(mapper::toResponse)
                .orElseThrow(() -> NotFoundException.of("Fine", fineId));
    }

    @Override
    public FineCalculationResponse calculateFine(FineCalculateRequest request, CurrentUser caller) {
        Loan loan = loans.findById(request.loanId())
                .filter(found -> caller.canAccessMember(found.getMemberId()))
                .orElseThrow(() -> NotFoundException.of("Loan", request.loanId()));
        int daysOverdue = fineCalculator.daysOverdue(loan);
        return new FineCalculationResponse(loan.getId(), daysOverdue, fineCalculator.amountFor(daysOverdue));
    }

    @Override
    @Transactional
    public FineResponse payFine(Long fineId, FinePayRequest request, CurrentUser caller) {
        Fine fine = fines.findByIdForUpdate(fineId)
                .filter(found -> caller.canAccessMember(found.getMemberId()))
                .orElseThrow(() -> NotFoundException.of("Fine", fineId));
        if (fine.getStatus() == FineStatus.PAID) {
            throw new ConflictException(ErrorCode.ALREADY_PAID, "This fine has already been paid");
        }
        fine.setStatus(FineStatus.PAID);
        fine.setPaidAt(clock.now());
        String receipt = request == null || request.mpesaReceipt() == null ? null : request.mpesaReceipt().trim();
        fine.setMpesaReceipt(receipt == null || receipt.isEmpty() ? null : receipt);
        return mapper.toResponse(fine);
    }
}