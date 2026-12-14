package ke.ac.kisii.library.service.reservation.impl;

import ke.ac.kisii.library.config.LibraryClock;
import ke.ac.kisii.library.config.LibraryProperties;
import ke.ac.kisii.library.dto.request.PageQuery;
import ke.ac.kisii.library.dto.request.ReservationInput;
import ke.ac.kisii.library.dto.response.PagedResponse;
import ke.ac.kisii.library.dto.response.ReservationResponse;
import ke.ac.kisii.library.entity.book.Book;
import ke.ac.kisii.library.entity.member.Member;
import ke.ac.kisii.library.entity.reservation.Reservation;
import ke.ac.kisii.library.enums.LoanStatus;
import ke.ac.kisii.library.enums.ReservationStatus;
import ke.ac.kisii.library.exception.BadRequestException;
import ke.ac.kisii.library.exception.ConflictException;
import ke.ac.kisii.library.exception.ErrorCode;
import ke.ac.kisii.library.exception.NotFoundException;
import ke.ac.kisii.library.mapper.reservation.ReservationMapper;
import ke.ac.kisii.library.repository.book.BookRepository;
import ke.ac.kisii.library.repository.loan.LoanRepository;
import ke.ac.kisii.library.repository.member.MemberRepository;
import ke.ac.kisii.library.repository.reservation.ReservationRepository;
import ke.ac.kisii.library.security.CurrentUser;
import ke.ac.kisii.library.service.reservation.ReservationService;
import ke.ac.kisii.library.util.Paging;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReservationServiceImpl implements ReservationService {

    private static final List<ReservationStatus> OPEN =
            List.of(ReservationStatus.WAITING, ReservationStatus.READY);

    private final ReservationRepository reservations;
    private final BookRepository books;
    private final MemberRepository members;
    private final LoanRepository loans;
    private final ReservationQueue reservationQueue;
    private final ReservationMapper mapper;
    private final LibraryProperties properties;
    private final LibraryClock clock;

    @Override
    public PagedResponse<ReservationResponse> listReservations(PageQuery pageQuery, CurrentUser caller) {
        var pageable = Paging.of(pageQuery, Sort.by(Sort.Order.desc("reservedAt"), Sort.Order.desc("id")));
        var page = caller.isLibrarian()
                ? reservations.findAll(pageable)
                : reservations.findByMemberId(caller.memberId(), pageable);
        return Paging.toResponse(page, pageQuery, mapper::toResponse);
    }

    /**
     * If a copy is free right now it is held for the member immediately (READY, with a pickup deadline),
     * otherwise the member joins the queue (WAITING).
     */
    @Override
    @Transactional
    public ReservationResponse createReservation(ReservationInput input, CurrentUser caller) {
        Long memberId = input.memberId();
        if (!caller.isLibrarian() && !caller.isSelf(memberId)) {
            throw new BadRequestException("memberId must be your own member id");
        }
        Book book = books.findByIdForUpdate(input.bookId())
                .orElseThrow(() -> NotFoundException.of("Book", input.bookId()));
        Member member = members.findById(memberId)
                .orElseThrow(() -> NotFoundException.of("Member", memberId));

        if (!member.isActive()) {
            throw new ConflictException(ErrorCode.MEMBER_INACTIVE, "This member account is deactivated");
        }
        if (loans.existsByMemberIdAndBookIdAndStatus(memberId, book.getId(), LoanStatus.ACTIVE)) {
            throw new ConflictException(ErrorCode.ALREADY_BORROWED, "The member already has this book on loan");
        }
        if (reservations.existsByBookIdAndMemberIdAndStatusIn(book.getId(), memberId, OPEN)) {
            throw alreadyReserved();
        }

        Reservation reservation = new Reservation();
        reservation.setBookId(book.getId());
        reservation.setMemberId(memberId);
        reservation.setReservedAt(clock.now());

        long held = reservations.countByBookIdAndStatus(book.getId(), ReservationStatus.READY);
        if (book.getAvailableCopies() - held > 0) {
            reservation.setStatus(ReservationStatus.READY);
            reservation.setExpiresAt(clock.now().plus(Duration.ofHours(properties.reservationHoldHours())));
        } else {
            reservation.setStatus(ReservationStatus.WAITING);
        }
        try {
            return mapper.toResponse(reservations.saveAndFlush(reservation));
        } catch (DataIntegrityViolationException ex) {
            throw alreadyReserved();
        }
    }

    @Override
    public ReservationResponse getReservation(Long reservationId, CurrentUser caller) {
        return reservations.findById(reservationId)
                .filter(reservation -> caller.canAccessMember(reservation.getMemberId()))
                .map(mapper::toResponse)
                .orElseThrow(() -> NotFoundException.of("Reservation", reservationId));
    }

    @Override
    @Transactional
    public void cancelReservation(Long reservationId, CurrentUser caller) {
        Long bookId = reservations.findById(reservationId)
                .filter(reservation -> caller.canAccessMember(reservation.getMemberId()))
                .map(Reservation::getBookId)
                .orElseThrow(() -> NotFoundException.of("Reservation", reservationId));

        Book book = books.findByIdForUpdate(bookId).orElseThrow(() -> NotFoundException.of("Book", bookId));
        // Re-read after the lock: the reservation may have been fulfilled or cancelled meanwhile.
        Reservation reservation = reservations.findById(reservationId)
                .orElseThrow(() -> NotFoundException.of("Reservation", reservationId));

        switch (reservation.getStatus()) {
            case CANCELLED -> { /* already cancelled: nothing to do (idempotent) */ }
            case FULFILLED -> throw NotFoundException.of("Reservation", reservationId); // 409 is not documented
            case WAITING -> reservation.setStatus(ReservationStatus.CANCELLED);
            case READY -> {
                reservation.setStatus(ReservationStatus.CANCELLED);
                reservations.flush();
                reservationQueue.promoteNext(book); // the held copy goes to the next person
            }
        }
    }

    private static ConflictException alreadyReserved() {
        return new ConflictException(ErrorCode.ALREADY_RESERVED, "The member already has an open reservation for this book");
    }
}