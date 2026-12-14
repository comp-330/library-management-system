package ke.ac.kisii.library.controller.member;

import jakarta.validation.Valid;
import ke.ac.kisii.library.dto.request.MemberInput;
import ke.ac.kisii.library.dto.request.MemberPatch;
import ke.ac.kisii.library.dto.request.PageQuery;
import ke.ac.kisii.library.dto.response.MemberResponse;
import ke.ac.kisii.library.dto.response.PagedResponse;
import ke.ac.kisii.library.security.Access;
import ke.ac.kisii.library.service.member.MemberService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/members")
@RequiredArgsConstructor
public class MemberController {

    private final MemberService memberService;

    @GetMapping
    @PreAuthorize(Access.LIBRARIAN)
    public PagedResponse<MemberResponse> listMembers(@Valid PageQuery pageQuery) {
        return memberService.listMembers(pageQuery);
    }

    /** Public route: security is opened for POST /members in SecurityConfig. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MemberResponse registerMember(@Valid @RequestBody MemberInput input) {
        return memberService.registerMember(input);
    }

    @GetMapping("/{memberId}")
    @PreAuthorize(Access.SELF_OR_LIBRARIAN)
    public MemberResponse getMember(@PathVariable Long memberId) {
        return memberService.getMember(memberId);
    }

    @PatchMapping("/{memberId}")
    @PreAuthorize(Access.SELF_OR_LIBRARIAN)
    public MemberResponse updateMember(@PathVariable Long memberId,
                                       @Valid @RequestBody MemberPatch patch) {
        return memberService.updateMember(memberId, patch);
    }

    @PostMapping("/{memberId}/deactivate")
    @PreAuthorize(Access.LIBRARIAN)
    public MemberResponse deactivateMember(@PathVariable Long memberId) {
        return memberService.deactivateMember(memberId);
    }
}