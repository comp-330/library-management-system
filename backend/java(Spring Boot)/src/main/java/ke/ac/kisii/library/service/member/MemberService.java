package ke.ac.kisii.library.service.member;

import ke.ac.kisii.library.dto.request.MemberInput;
import ke.ac.kisii.library.dto.request.MemberPatch;
import ke.ac.kisii.library.dto.request.PageQuery;
import ke.ac.kisii.library.dto.response.MemberResponse;
import ke.ac.kisii.library.dto.response.PagedResponse;

public interface MemberService {

    PagedResponse<MemberResponse> listMembers(PageQuery pageQuery);

    /** Duplicate regNo or email: ConflictException (409). The role is always member. */
    MemberResponse registerMember(MemberInput input);

    /** Missing member: NotFoundException (404). Self-or-librarian is checked by the controller. */
    MemberResponse getMember(Long memberId);

    MemberResponse updateMember(Long memberId, MemberPatch patch);

    /** Idempotent: deactivating an inactive member still returns 200. */
    MemberResponse deactivateMember(Long memberId);
}