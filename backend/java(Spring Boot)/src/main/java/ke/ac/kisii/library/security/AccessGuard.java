package ke.ac.kisii.library.security;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

/** Used from @PreAuthorize expressions, see Access.SELF_OR_LIBRARIAN. */
@Component("accessGuard")
public class AccessGuard {

    /** True when the caller is a librarian, or is the member whose id is given. */
    public boolean isSelfOrLibrarian(Authentication authentication, Long memberId) {
        return authentication != null
                && authentication.getPrincipal() instanceof CurrentUser user
                && user.canAccessMember(memberId);
    }
}