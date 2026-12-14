package ke.ac.kisii.library.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import ke.ac.kisii.library.enums.MemberType;

/** Never contains the password. */
public record MemberResponse(
        Long id,
        String regNo,
        String fullName,
        String email,
        String phone,
        MemberType memberType,
        @JsonProperty("isActive") Boolean isActive) {
}