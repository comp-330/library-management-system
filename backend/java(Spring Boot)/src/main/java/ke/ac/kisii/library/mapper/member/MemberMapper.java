package ke.ac.kisii.library.mapper.member;

import ke.ac.kisii.library.dto.request.MemberInput;
import ke.ac.kisii.library.dto.request.MemberPatch;
import ke.ac.kisii.library.dto.response.MemberResponse;
import ke.ac.kisii.library.entity.member.Member;
import ke.ac.kisii.library.enums.MemberType;
import ke.ac.kisii.library.enums.Role;
import org.springframework.stereotype.Service;

@Service
public class MemberMapper {

    public MemberResponse toResponse(Member member) {
        return new MemberResponse(
                member.getId(),
                member.getRegNo(),
                member.getFullName(),
                member.getEmail(),
                member.getPhone(),
                member.getMemberType(),
                member.isActive());
    }

    /** Self-registration always creates a plain member; librarians are created by seeding or by database admins. */
    public Member toEntity(MemberInput input, String passwordHash) {
        Member member = new Member();
        member.setRegNo(input.regNo().trim());
        member.setFullName(input.fullName().trim());
        member.setEmail(normalizeEmail(input.email()));
        member.setPhone(trimToNull(input.phone()));
        member.setMemberType(input.memberType() != null ? input.memberType() : MemberType.STUDENT);
        member.setPasswordHash(passwordHash);
        member.setRole(Role.MEMBER);
        member.setActive(true);
        return member;
    }

    /** Only the fields present in the patch are changed. */
    public void applyPatch(Member member, MemberPatch patch) {
        if (patch.fullName() != null) {
            member.setFullName(patch.fullName().trim());
        }
        if (patch.email() != null) {
            member.setEmail(normalizeEmail(patch.email()));
        }
        if (patch.phone() != null) {
            member.setPhone(trimToNull(patch.phone()));
        }
    }

    public static String normalizeEmail(String email) {
        return email.trim().toLowerCase();
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}