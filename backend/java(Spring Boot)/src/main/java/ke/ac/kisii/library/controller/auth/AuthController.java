package ke.ac.kisii.library.controller.auth;

import jakarta.validation.Valid;
import ke.ac.kisii.library.dto.request.LoginRequest;
import ke.ac.kisii.library.dto.response.LoginResponse;
import ke.ac.kisii.library.service.auth.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }
}