package ke.ac.kisii.library.service.loan.impl;

import ke.ac.kisii.library.config.LibraryClock;
import ke.ac.kisii.library.config.LibraryProperties;
import ke.ac.kisii.library.dto.request.LoanInput;
import ke.ac.kisii.library.dto.request.PageQuery;
import ke.ac.kisii.library.dto.response.LoanResponse;
import ke.ac.kisii.library.dto.response.PagedResponse;
import ke.ac.kisii.library.entity.book.Book;
import ke.ac.kisii.library.entity.fine.Fine;
import ke.ac.kisii.library.entity.loan.Loan;
import ke.ac.kisii.library.entity.member.Member;
import ke.ac.kisii.library.enums.FineReason;
import ke.ac.kisii.library.enums.FineStatus;
import ke.ac.kisii.library.enums.LoanStatus;
import ke.ac.kisii.library.enums.ReservationStatus;
import ke.ac.kisii.library.event.FineIssuedEvent;
import ke.ac.kisii.library.exception.BadRequestException;
import ke.ac.kisii.library.exception.ConflictException;
import ke.ac.kisii.library.exception.ErrorCode;
import ke.ac.kisii.library.exception.ForbiddenException;
import ke.ac.kisii.library.exception.NotFoundException;
import ke.ac.kisii.library.mapper.loan.LoanMapper;
import ke.ac.kisii.library.repository.book.BookRepository;
import ke.ac.kisii.library.repository.fine.FineRepository;
import ke.ac.kisii.library.repository.loan.LoanRepository;
import ke.ac.kisii.library.repository.loan.LoanSpecifications;
import ke.ac.kisii.library.repository.member.MemberRepository;
import ke.ac.kisii.library.repository.reservation.ReservationRepository;
import ke.ac.kisii.library.security.CurrentUser;
import ke.ac.kisii.library.service.fine.impl.FineCalculator;
import ke.ac.kisii.library.service.loan.LoanService;
import ke.ac.kisii.library.service.reservation.impl.ReservationQueue;
import ke.ac.kisii.library.util.Paging;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * Lock order is always: the loan row first (return, renew), then the book row. Borrow locks only the
 * book row. Nothing locks a book and then a loan, so two requests cannot deadlock each other.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LoanServiceImpl implements LoanService {

    private static final List<ReservationStatus> OPEN_RESERVATIONS =
            List.of(ReservationStatus.WAITING, ReservationStatus.READY);

    private final LoanRepository loans;
    private final BookRepository books;
    private final MemberRepository members;
    private final ReservationRepository reservations;
    private final FineRepository fines;
    private final LoanMapper mapper;
    private final LibraryProperties properties;
    private final LibraryClock clock;
    private final FineCalculator fineCalculator;
    private final ReservationQueue reservationQueue;
    private final ApplicationEventPublisher events;

    @Override
    public PagedResponse<LoanResponse> listLoans(Long memberId, LoanStatus status, PageQuery pageQuery,
                                                 CurrentUser caller) {
        Long effectiveMemberId = caller.isLibrarian() ? memberId : caller.memberId();
        var spec = LoanSpecifications.matching(effectiveMemberId, status, clock.today());
        var sort = Sort.by(Sort.Order.desc("borrowedAt"), Sort.Order.desc("id"));
        var page = loans.findAll(spec, Paging.of(pageQuery, sort));
        return Paging.toResponse(page, pageQuery, mapper::toResponse);
    }

    @Override
    @Transactional
    public LoanResponse borrowBook(LoanInput input, CurrentUser caller) {
        Long memberId = input.memberId();
        if (!caller.isLibrarian() && !caller.isSelf(memberId)) {
            throw new BadRequestException("memberId must be your own member id");
        }

        // The book row lock serialises everyone borrowing, returning or reserving this book.
        Book book = books.findByIdForUpdate(input.bookId())
                .orElseThrow(() -> NotFoundException.of("Book", input.bookId()));
        Member member = members.findById(memberId)
                .orElseThrow(() -> NotFoundException.of("Member", memberId));

        if (!member.isActive()) {
            throw new ConflictException(ErrorCode.MEMBER_INACTIVE, "This member account is deactivated");
        }
        if (fines.existsByMemberIdAndStatus(memberId, FineStatus.UNPAID)) {
            throw new ConflictException(ErrorCode.UNPAID_FINES, "The member has unpaid fines");
        }
        if (loans.countByMemberIdAndStatus(memberId, LoanStatus.ACTIVE) >= properties.maxConcurrentLoans()) {
            throw new ConflictException(ErrorCode.LOAN_LIMIT_REACHED,
                    "The member already has " + properties.maxConcurrentLoans() + " books on loan");
        }
        if (loans.existsByMemberIdAndBookIdAndStatus(memberId, book.getId(), LoanStatus.ACTIVE)) {
            throw new ConflictException(ErrorCode.ALREADY_BORROWED, "The member already has this book on loan");
        }

        // Copies held for OTHER members' READY reservations are not free. The member's own held copy is.
        long heldForOthers = reservations.countByBookIdAndStatusAndMemberIdNot(
                book.getId(), ReservationStatus.READY, memberId);
        if (book.getAvailableCopies() - heldForOthers <= 0) {
            throw new ConflictException(ErrorCode.NO_COPIES_AVAILABLE, "No copies of this book are available");
        }

        book.setAvailableCopies(book.getAvailableCopies() - 1);
        reservations.findFirstByBookIdAndMemberIdAndStatus(book.getId(), memberId, ReservationStatus.READY)
                .ifPresent(reservation -> reservation.setStatus(ReservationStatus.FULFILLED));

        Loan loan = new Loan();
        loan.setBookId(book.getId());
        loan.setMemberId(memberId);
        loan.setBorrowedAt(clock.now());
        loan.setDueDate(clock.today().plusDays(properties.loanPeriodDays()));
        loan.setRenewalCount(0);
        loan.setStatus(LoanStatus.ACTIVE);
        try {
            return mapper.toResponse(loans.saveAndFlush(loan));
        } catch (DataIntegrityViolationException ex) {
            // The unique index on (member, book) for active loans caught a race.
            throw new ConflictException(ErrorCode.ALREADY_BORROWED, "The member already has this book on loan");
        }
    }

    @Override
    public LoanResponse getLoan(Long loanId, CurrentUser caller) {
        Loan loan = loans.findById(loanId).orElseThrow(() -> NotFoundException.of("Loan", loanId));
        if (!caller.canAccessMember(loan.getMemberId())) {
            throw new ForbiddenException("You are not allowed to view this loan");
        }
        return mapper.toResponse(loan);
    }

    @Override
    @Transactional
    public LoanResponse returnLoan(Long loanId, CurrentUser caller) {
        Loan loan = loans.findByIdForUpdate(loanId).orElseThrow(() -> NotFoundException.of("Loan", loanId));
        if (!caller.canAccessMember(loan.getMemberId())) {
            throw NotFoundException.of("Loan", loanId); // 403 is not documented here (D-06)
        }
        if (loan.getStatus() == LoanStatus.RETURNED) {
            throw new ConflictException(ErrorCode.ALREADY_RETURNED, "This loan has already been returned");
        }
        Book book = books.findByIdForUpdate(loan.getBookId())
                .orElseThrow(() -> NotFoundException.of("Book", loan.getBookId()));

        loan.setReturnedAt(clock.now());
        loan.setStatus(LoanStatus.RETURNED);
        book.setAvailableCopies(Math.min(book.getTotalCopies(), book.getAvailableCopies() + 1));

        int daysLate = fineCalculator.daysOverdue(loan);
        if (daysLate > 0 && !fines.existsByLoanIdAndReason(loan.getId(), FineReason.OVERDUE)) {
            BigDecimal amount = fineCalculator.amountFor(daysLate);
            Fine fine = new Fine();
            fine.setLoanId(loan.getId());
            fine.setMemberId(loan.getMemberId());
            fine.setAmount(amount);
            fine.setReason(FineReason.OVERDUE);
            fine.setStatus(FineStatus.UNPAID);
            fine.setIssuedAt(clock.now());
            fines.save(fine);
            events.publishEvent(new FineIssuedEvent(fine.getId(), loan.getMemberId(), amount));
        }

        reservationQueue.promoteNext(book); // the freed copy goes to the first person waiting
        return mapper.toResponse(loan);
    }

    @Override
    @Transactional
    public LoanResponse renewLoan(Long loanId, CurrentUser caller) {
        Loan loan = loans.findByIdForUpdate(loanId).orElseThrow(() -> NotFoundException.of("Loan", loanId));
        if (!caller.canAccessMember(loan.getMemberId())) {
            throw NotFoundException.of("Loan", loanId);
        }
        if (loan.getStatus() == LoanStatus.RETURNED) {
            throw new ConflictException(ErrorCode.ALREADY_RETURNED, "This loan has already been returned");
        }
        if (loan.getRenewalCount() >= properties.maxRenewals()) {
            throw new ConflictException(ErrorCode.RENEWAL_LIMIT_REACHED,
                    "A loan can be renewed at most " + properties.maxRenewals() + " times");
        }
        if (reservations.existsByBookIdAndStatusInAndMemberIdNot(
                loan.getBookId(), OPEN_RESERVATIONS, loan.getMemberId())) {
            throw new ConflictException(ErrorCode.BOOK_RESERVED, "Another member has reserved this book");
        }
        loan.setDueDate(loan.getDueDate().plusDays(properties.renewalPeriodDays()));
        loan.setRenewalCount(loan.getRenewalCount() + 1);
        return mapper.toResponse(loan);
    }
}