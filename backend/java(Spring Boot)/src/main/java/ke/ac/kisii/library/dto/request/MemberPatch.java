package ke.ac.kisii.library.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

/** Partial update: a null field means "leave unchanged". */
public record MemberPatch(
        @Size(min = 1, max = 150) String fullName,
        @Email String email,
        String phone) {
}