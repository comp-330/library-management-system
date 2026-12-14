package ke.ac.kisii.library.service.member.impl;

import ke.ac.kisii.library.dto.request.MemberInput;
import ke.ac.kisii.library.dto.request.MemberPatch;
import ke.ac.kisii.library.dto.request.PageQuery;
import ke.ac.kisii.library.dto.response.MemberResponse;
import ke.ac.kisii.library.dto.response.PagedResponse;
import ke.ac.kisii.library.entity.member.Member;
import ke.ac.kisii.library.exception.BadRequestException;
import ke.ac.kisii.library.exception.ConflictException;
import ke.ac.kisii.library.exception.ErrorCode;
import ke.ac.kisii.library.exception.NotFoundException;
import ke.ac.kisii.library.mapper.member.MemberMapper;
import ke.ac.kisii.library.repository.member.MemberRepository;
import ke.ac.kisii.library.service.member.MemberService;
import ke.ac.kisii.library.util.Paging;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MemberServiceImpl implements MemberService {

    /** D-02: the contract leaves password optional, but a member without one could never log in. */
    private static final int MIN_PASSWORD_LENGTH = 8;
    private static final int MAX_PASSWORD_BYTES = 72; // BCrypt limit

    private final MemberRepository members;
    private final MemberMapper mapper;
    private final PasswordEncoder passwordEncoder;

    @Override
    public PagedResponse<MemberResponse> listMembers(PageQuery pageQuery) {
        var page = members.findAll(Paging.of(pageQuery, Sort.by("id")));
        return Paging.toResponse(page, pageQuery, mapper::toResponse);
    }

    @Override
    @Transactional
    public MemberResponse registerMember(MemberInput input) {
        checkPassword(input.password());
        if (members.existsByRegNoIgnoreCase(input.regNo().trim())) {
            throw duplicateRegNo();
        }
        if (members.existsByEmailIgnoreCase(MemberMapper.normalizeEmail(input.email()))) {
            throw duplicateEmail();
        }
        Member member = mapper.toEntity(input, passwordEncoder.encode(input.password()));
        try {
            return mapper.toResponse(members.saveAndFlush(member));
        } catch (DataIntegrityViolationException ex) {
            // Two identical registrations raced past the checks above; the unique indexes caught it.
            throw new ConflictException(ErrorCode.CONFLICT, "A member with this registration number or email already exists");
        }
    }

    @Override
    public MemberResponse getMember(Long memberId) {
        return mapper.toResponse(find(memberId));
    }

    @Override
    @Transactional
    public MemberResponse updateMember(Long memberId, MemberPatch patch) {
        Member member = find(memberId);
        if (patch.email() != null) {
            String email = MemberMapper.normalizeEmail(patch.email());
            if (!email.equals(member.getEmail()) && members.existsByEmailIgnoreCaseAndIdNot(email, memberId)) {
                throw duplicateEmail();
            }
        }
        mapper.applyPatch(member, patch);
        try {
            return mapper.toResponse(members.saveAndFlush(member));
        } catch (DataIntegrityViolationException ex) {
            throw duplicateEmail();
        }
    }

    @Override
    @Transactional
    public MemberResponse deactivateMember(Long memberId) {
        Member member = find(memberId);
        member.setActive(false);
        return mapper.toResponse(members.save(member));
    }

    private Member find(Long memberId) {
        return members.findById(memberId).orElseThrow(() -> NotFoundException.of("Member", memberId));
    }

    private static void checkPassword(String password) {
        if (password == null || password.isBlank()) {
            throw new BadRequestException("password is required");
        }
        if (password.length() < MIN_PASSWORD_LENGTH) {
            throw new BadRequestException("password must be at least " + MIN_PASSWORD_LENGTH + " characters");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new BadRequestException("password is too long");
        }
    }

    private static ConflictException duplicateRegNo() {
        return new ConflictException(ErrorCode.DUPLICATE_REG_NO, "A member with this registration number already exists");
    }

    private static ConflictException duplicateEmail() {
        return new ConflictException(ErrorCode.DUPLICATE_EMAIL, "A member with this email already exists");
    }
}