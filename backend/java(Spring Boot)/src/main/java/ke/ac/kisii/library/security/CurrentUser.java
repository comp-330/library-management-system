package ke.ac.kisii.library.security;

import ke.ac.kisii.library.enums.Role;

/**
 * The authenticated caller, built from the validated JWT and stored as the
 * authentication principal. Controllers receive it via @AuthenticationPrincipal.
 */
public record CurrentUser(Long memberId, Role role) {

    public boolean isLibrarian() {
        return role == Role.LIBRARIAN;
    }

    public boolean isSelf(Long id) {
        return memberId != null && memberId.equals(id);
    }

    public boolean canAccessMember(Long id) {
        return isLibrarian() || isSelf(id);
    }
}