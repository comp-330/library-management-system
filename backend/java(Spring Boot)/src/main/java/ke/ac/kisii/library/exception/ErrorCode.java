package ke.ac.kisii.library.exception;

/** The values of the contract's Error.code field (Appendix B of the design document). */
public final class ErrorCode {

    public static final String BAD_REQUEST = "BAD_REQUEST";
    public static final String UNAUTHORIZED = "UNAUTHORIZED";
    public static final String FORBIDDEN = "FORBIDDEN";
    public static final String NOT_FOUND = "NOT_FOUND";
    public static final String CONFLICT = "CONFLICT";
    public static final String SERVICE_UNAVAILABLE = "SERVICE_UNAVAILABLE";
    public static final String INTERNAL_ERROR = "INTERNAL_ERROR";

    // 409 conflicts
    public static final String NO_COPIES_AVAILABLE = "NO_COPIES_AVAILABLE";
    public static final String UNPAID_FINES = "UNPAID_FINES";
    public static final String MEMBER_INACTIVE = "MEMBER_INACTIVE";
    public static final String LOAN_LIMIT_REACHED = "LOAN_LIMIT_REACHED";
    public static final String ALREADY_BORROWED = "ALREADY_BORROWED";
    public static final String RENEWAL_LIMIT_REACHED = "RENEWAL_LIMIT_REACHED";
    public static final String BOOK_RESERVED = "BOOK_RESERVED";
    public static final String ALREADY_RETURNED = "ALREADY_RETURNED";
    public static final String ALREADY_PAID = "ALREADY_PAID";
    public static final String ALREADY_RESERVED = "ALREADY_RESERVED";
    public static final String DUPLICATE_ISBN = "DUPLICATE_ISBN";
    public static final String DUPLICATE_REG_NO = "DUPLICATE_REG_NO";
    public static final String DUPLICATE_EMAIL = "DUPLICATE_EMAIL";
    public static final String DUPLICATE_NAME = "DUPLICATE_NAME";
    public static final String BOOK_IN_USE = "BOOK_IN_USE";

    private ErrorCode() {
    }
}