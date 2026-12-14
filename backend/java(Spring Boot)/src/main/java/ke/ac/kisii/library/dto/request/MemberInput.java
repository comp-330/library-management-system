package ke.ac.kisii.library.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import ke.ac.kisii.library.enums.MemberType;

/**
 * Registration payload. The contract marks password optional; whether to require
 * it is decision D-02, so that rule lives in MemberService, not here.
 */
public record MemberInput(
        @NotBlank @Size(max = 30) String regNo,
        @NotBlank @Size(max = 150) String fullName,
        @NotBlank @Email String email,
        String phone,
        MemberType memberType,
        String password) {

    /** Keeps the password out of logs. */
    @Override
    public String toString() {
        return "MemberInput[regNo=" + regNo + ", email=" + email + "]";
    }
}