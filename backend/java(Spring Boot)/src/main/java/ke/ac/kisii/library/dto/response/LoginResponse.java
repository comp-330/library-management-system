package ke.ac.kisii.library.dto.response;

import ke.ac.kisii.library.enums.Role;

public record LoginResponse(String token, Long memberId, Role role) {
}