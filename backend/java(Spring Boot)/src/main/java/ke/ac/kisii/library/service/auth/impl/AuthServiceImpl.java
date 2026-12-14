package ke.ac.kisii.library.service.auth.impl;

import ke.ac.kisii.library.dto.request.LoginRequest;
import ke.ac.kisii.library.dto.response.LoginResponse;
import ke.ac.kisii.library.entity.member.Member;
import ke.ac.kisii.library.exception.UnauthorizedException;
import ke.ac.kisii.library.repository.member.MemberRepository;
import ke.ac.kisii.library.security.JwtService;
import ke.ac.kisii.library.service.auth.AuthService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

@Service
public class AuthServiceImpl implements AuthService {

    private static final String INVALID = "Invalid email or password";
    private static final int BCRYPT_MAX_BYTES = 72;

    private final MemberRepository members;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    /** Compared against when the email is unknown, so unknown and wrong-password take the same time. */
    private final String dummyHash;

    public AuthServiceImpl(MemberRepository members, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.members = members;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.dummyHash = passwordEncoder.encode("timing-equaliser");
    }

    @Override
    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        Optional<Member> found = members.findByEmailIgnoreCase(request.email().trim());
        String hash = found.map(Member::getPasswordHash).orElse(dummyHash);
        boolean tooLong = request.password().getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES;
        boolean passwordMatches = !tooLong && passwordEncoder.matches(request.password(), hash);

        if (found.isEmpty() || !passwordMatches || !found.get().isActive()) {
            throw new UnauthorizedException(INVALID);
        }
        Member member = found.get();
        return new LoginResponse(jwtService.generateToken(member.getId(), member.getRole()),
                member.getId(), member.getRole());
    }
}