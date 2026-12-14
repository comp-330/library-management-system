package ke.ac.kisii.library.exception;

import org.springframework.http.HttpStatus;

public class ConflictException extends ApiException {

    /** Use a specific constant from ErrorCode, for example ErrorCode.NO_COPIES_AVAILABLE. */
    public ConflictException(String code, String message) {
        super(HttpStatus.CONFLICT, code, message);
    }
}