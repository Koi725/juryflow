package pt.ua.juryflow.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import pt.ua.juryflow.common.security.JsonErrorWriter;

/**
 * Until a user with must_change_password has chosen a new password, only reading the profile, changing the
 * password and logging out are allowed; everything else answers 403 PASSWORD_CHANGE_REQUIRED.
 */
public class PasswordChangeGateFilter extends OncePerRequestFilter {

    public static final String CODE = "PASSWORD_CHANGE_REQUIRED";

    private static final Set<String> ALLOWED = Set.of("GET /api/me", "POST /api/me/password", "POST /api/auth/logout");

    private final JsonErrorWriter errorWriter;

    public PasswordChangeGateFilter(JsonErrorWriter errorWriter) {
        this.errorWriter = errorWriter;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null
                && authentication.getPrincipal() instanceof AuthenticatedUser user
                && user.mustChangePassword()
                && !ALLOWED.contains(request.getMethod() + " " + request.getRequestURI())) {
            errorWriter.write(request, response, HttpStatus.FORBIDDEN, CODE,
                    "You must change your password before using the application");
            return;
        }
        chain.doFilter(request, response);
    }
}
