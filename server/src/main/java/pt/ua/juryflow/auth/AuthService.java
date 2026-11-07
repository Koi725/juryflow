package pt.ua.juryflow.auth;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.ua.juryflow.audit.FailureReason;
import pt.ua.juryflow.audit.LoginAuditService;
import pt.ua.juryflow.auth.dto.LoginRequest;
import pt.ua.juryflow.auth.dto.LoginResponse;
import pt.ua.juryflow.common.error.TooManyRequestsException;
import pt.ua.juryflow.common.error.UnauthorizedException;
import pt.ua.juryflow.user.User;
import pt.ua.juryflow.user.UserRepository;
import pt.ua.juryflow.user.dto.UserResponse;

@Service
public class AuthService {

    private static final String INVALID_CREDENTIALS = "Invalid username or password";

    private final UserRepository userRepository;
    private final AuthTokenRepository authTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenFactory tokenFactory;
    private final AuthProperties properties;
    private final Clock clock;
    private final LoginRateLimiter rateLimiter;
    private final LoginAuditService audit;

    public AuthService(
            UserRepository userRepository,
            AuthTokenRepository authTokenRepository,
            PasswordEncoder passwordEncoder,
            TokenFactory tokenFactory,
            AuthProperties properties,
            Clock clock,
            LoginRateLimiter rateLimiter,
            LoginAuditService audit) {
        this.userRepository = userRepository;
        this.authTokenRepository = authTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenFactory = tokenFactory;
        this.properties = properties;
        this.clock = clock;
        this.rateLimiter = rateLimiter;
        this.audit = audit;
    }

    /** Failed attempts are counted per username and per client address; too many in a row answer 429. */
    @Transactional
    public LoginResponse login(LoginRequest request, String clientAddress) {
        String username = request.username().trim();
        try {
            rateLimiter.checkAllowed(username, clientAddress);
        } catch (TooManyRequestsException e) {
            audit.recordFailure(null, username, FailureReason.RATE_LIMITED, clientAddress);
            throw e;
        }
        User found = userRepository.findByUsername(username).orElse(null);
        FailureReason failure = failureOf(found, request.password());
        if (failure != null) {
            rateLimiter.recordFailure(username, clientAddress);
            audit.recordFailure(found == null ? null : found.getId(), username, failure, clientAddress);
            throw new UnauthorizedException(INVALID_CREDENTIALS);
        }
        User user = found;
        rateLimiter.recordSuccess(username);
        audit.recordSuccess(user.getId(), username, clientAddress);

        Instant now = clock.instant();
        Instant expiresAt = now.plus(properties.tokenTtl());
        IssuedToken issued = tokenFactory.issue();
        authTokenRepository.save(new AuthToken(issued.hash(), user, now, expiresAt));

        return LoginResponse.bearer(issued.rawValue(), expiresAt, UserResponse.from(user));
    }

    private FailureReason failureOf(User user, String password) {
        if (user == null) {
            return FailureReason.UNKNOWN_USER;
        }
        if (!user.isActive()) {
            return FailureReason.INACTIVE_USER;
        }
        return passwordEncoder.matches(password, user.getPasswordHash()) ? null : FailureReason.WRONG_PASSWORD;
    }

    /** Resolves a raw bearer token to its caller, or empty if unknown, expired, revoked or the user is inactive. */
    @Transactional(readOnly = true)
    public Optional<AuthenticatedUser> authenticate(String rawToken) {
        return authTokenRepository.findByTokenHashWithUser(tokenFactory.hash(rawToken))
                .filter(token -> token.isUsableAt(clock.instant()))
                .filter(token -> token.getUser().isActive())
                .map(token -> new AuthenticatedUser(
                        token.getUser().getId(),
                        token.getUser().getUsername(),
                        token.getUser().getRole(),
                        token.getUser().isAdmin(),
                        token.getId(),
                        token.getUser().isMustChangePassword()));
    }

    @Transactional
    public void logout(AuthenticatedUser caller) {
        authTokenRepository.findById(caller.tokenId()).ifPresent(AuthToken::revoke);
    }
}
