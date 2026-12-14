package ke.ac.kisii.library.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import ke.ac.kisii.library.exception.ErrorCode;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.function.LongPredicate;

/**
 * Reads the bearer token and, if it is valid and the member is still active, authenticates the request
 * with a CurrentUser principal. An invalid token, or a token of a deactivated or deleted member, leaves the
 * request anonymous: public routes still work and protected routes get 401 from the entry point.
 *
 * Not a Spring bean on purpose; SecurityConfig adds it to the security chain.
 */
public class JwtAuthFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final LongPredicate memberIsActive;
    private final JsonErrorWriter errorWriter;

    public JwtAuthFilter(JwtService jwtService, LongPredicate memberIsActive, JsonErrorWriter errorWriter) {
        this.jwtService = jwtService;
        this.memberIsActive = memberIsActive;
        this.errorWriter = errorWriter;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith(BEARER_PREFIX)
                && SecurityContextHolder.getContext().getAuthentication() == null) {
            Optional<CurrentUser> parsed = jwtService.parse(header.substring(BEARER_PREFIX.length()).trim());
            if (parsed.isPresent()) {
                CurrentUser user = parsed.get();
                try {
                    if (memberIsActive.test(user.memberId())) {
                        var authentication = new UsernamePasswordAuthenticationToken(
                                user, null, List.of(new SimpleGrantedAuthority("ROLE_" + user.role().name())));
                        authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                        SecurityContextHolder.getContext().setAuthentication(authentication);
                    }
                } catch (DataAccessException | CannotCreateTransactionException ex) {
                    logger.error("Could not verify the member behind a token: database unavailable", ex);
                    errorWriter.write(response, HttpStatus.SERVICE_UNAVAILABLE, ErrorCode.SERVICE_UNAVAILABLE,
                            "The service is temporarily unavailable");
                    return;
                }
            }
        }
        filterChain.doFilter(request, response);
    }
}