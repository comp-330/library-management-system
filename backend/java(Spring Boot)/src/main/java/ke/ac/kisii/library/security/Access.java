package ke.ac.kisii.library.security;

/** Expressions for @PreAuthorize, kept in one place so they cannot drift apart. */
public final class Access {

    public static final String AUTHENTICATED = "isAuthenticated()";
    public static final String LIBRARIAN = "hasRole('LIBRARIAN')";
    public static final String SELF_OR_LIBRARIAN = "@accessGuard.isSelfOrLibrarian(authentication, #memberId)";

    private Access() {
    }
}