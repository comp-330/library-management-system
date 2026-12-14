package ke.ac.kisii.library.dto.response;

/** The shared error body used by every 4xx and 5xx response. */
public record ErrorResponse(String code, String message) {

    public static ErrorResponse of(String code, String message) {
        return new ErrorResponse(code, message);
    }
}