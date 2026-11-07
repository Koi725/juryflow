package pt.ua.juryflow.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Component;
import pt.ua.juryflow.common.error.TooManyRequestsException;

/**
 * In-memory limiter for failed logins, per username and per client address, over a sliding window.
 * State is lost on restart and is not shared between server instances; that is acceptable for one server.
 */
@Component
public class LoginRateLimiter {

    private static final int PURGE_THRESHOLD = 10_000;

    private final RateLimitProperties properties;
    private final Clock clock;
    private final Map<String, Deque<Instant>> byUsername = new HashMap<>();
    private final Map<String, Deque<Instant>> byAddress = new HashMap<>();

    public LoginRateLimiter(RateLimitProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
    }

    /** Throws 429 when the username or the address already used up its failures in the window. */
    public synchronized void checkAllowed(String username, String address) {
        Instant now = clock.instant();
        long wait = Math.max(
                secondsUntilFree(byUsername, usernameKey(username), properties.maxFailuresPerUsername(), now),
                secondsUntilFree(byAddress, address, properties.maxFailuresPerAddress(), now));
        if (wait > 0) {
            throw new TooManyRequestsException("Too many failed login attempts. Try again later.", wait);
        }
    }

    public synchronized void recordFailure(String username, String address) {
        Instant now = clock.instant();
        if (byUsername.size() + byAddress.size() > PURGE_THRESHOLD) {
            purgeExpired();
        }
        byUsername.computeIfAbsent(usernameKey(username), key -> new ArrayDeque<>()).addLast(now);
        byAddress.computeIfAbsent(address, key -> new ArrayDeque<>()).addLast(now);
    }

    /** A good login clears the username's counter; the address counter keeps counting. */
    public synchronized void recordSuccess(String username) {
        byUsername.remove(usernameKey(username));
    }

    /** Drops entries whose failures all left the window. Called by the scheduled cleanup. */
    public synchronized int purgeExpired() {
        Instant now = clock.instant();
        int before = byUsername.size() + byAddress.size();
        byUsername.values().removeIf(failures -> dropOld(failures, now).isEmpty());
        byAddress.values().removeIf(failures -> dropOld(failures, now).isEmpty());
        return before - byUsername.size() - byAddress.size();
    }

    private long secondsUntilFree(Map<String, Deque<Instant>> failuresByKey, String key, int max, Instant now) {
        Deque<Instant> failures = failuresByKey.get(key);
        if (failures == null) {
            return 0;
        }
        dropOld(failures, now);
        if (failures.size() < max) {
            return 0;
        }
        Instant freeAt = failures.peekFirst().plus(properties.window());
        return Math.max(1, Duration.between(now, freeAt).toSeconds() + 1);
    }

    private Deque<Instant> dropOld(Deque<Instant> failures, Instant now) {
        Instant limit = now.minus(properties.window());
        while (!failures.isEmpty() && !failures.peekFirst().isAfter(limit)) {
            failures.removeFirst();
        }
        return failures;
    }

    private static String usernameKey(String username) {
        return username.trim().toLowerCase(Locale.ROOT);
    }
}
