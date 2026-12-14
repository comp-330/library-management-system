package ke.ac.kisii.library.service.auth;

import ke.ac.kisii.library.dto.request.LoginRequest;
import ke.ac.kisii.library.dto.response.LoginResponse;

public interface AuthService {

    /**
     * Unknown email, wrong password and deactivated member all fail the same way:
     * UnauthorizedException (401) with one generic message.
     */
    LoginResponse login(LoginRequest request);
}