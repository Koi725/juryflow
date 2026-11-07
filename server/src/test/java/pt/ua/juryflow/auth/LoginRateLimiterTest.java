package pt.ua.juryflow.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import pt.ua.juryflow.common.error.TooManyRequestsException;

class LoginRateLimiterTest {

    /** A clock the tests can move. */
    private static final class MovableClock extends Clock {
        private Instant now = Instant.parse("2026-03-01T09:00:00Z");

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    private final MovableClock clock = new MovableClock();
    private final LoginRateLimiter limiter =
            new LoginRateLimiter(new RateLimitProperties(5, 8, Duration.ofMinutes(15)), clock);

    private void fail(String username, String address, int times) {
        for (int i = 0; i < times; i++) {
            limiter.checkAllowed(username, address);
            limiter.recordFailure(username, address);
        }
    }

    @Test
    void fiveFailuresAreAllowedAndTheSixthAttemptIsBlocked() {
        fail("ana", "10.0.0.1", 5);

        assertThatThrownBy(() -> limiter.checkAllowed("ana", "10.0.0.1"))
                .isInstanceOf(TooManyRequestsException.class)
                .satisfies(error -> {
                    TooManyRequestsException tooMany = (TooManyRequestsException) error;
                    assertThat(tooMany.getStatus().value()).isEqualTo(429);
                    assertThat(tooMany.getCode()).isEqualTo("TOO_MANY_ATTEMPTS");
                    assertThat(tooMany.getRetryAfterSeconds()).isBetween(1L, 15 * 60L + 1);
                });
    }

    @Test
    void usernamesAreComparedIgnoringCaseAndSpaces() {
        fail("Ana", "10.0.0.1", 5);

        assertThatThrownBy(() -> limiter.checkAllowed("  ana ", "10.0.0.2")).isInstanceOf(TooManyRequestsException.class);
    }

    @Test
    void otherUsernamesAreNotAffected() {
        fail("ana", "10.0.0.1", 5);

        assertThatCode(() -> limiter.checkAllowed("bruno", "10.0.0.2")).doesNotThrowAnyException();
    }

    @Test
    void anAddressIsBlockedAfterItsOwnLimitWhateverTheUsernames() {
        for (int i = 0; i < 8; i++) {
            fail("user" + i, "10.0.0.9", 1);
        }

        assertThatThrownBy(() -> limiter.checkAllowed("someone-new", "10.0.0.9")).isInstanceOf(TooManyRequestsException.class);
        assertThatCode(() -> limiter.checkAllowed("someone-new", "10.0.0.10")).doesNotThrowAnyException();
    }

    @Test
    void failuresAgeOutOfTheWindow() {
        fail("ana", "10.0.0.1", 5);

        clock.advance(Duration.ofMinutes(15).plusSeconds(1));

        assertThatCode(() -> limiter.checkAllowed("ana", "10.0.0.1")).doesNotThrowAnyException();
    }

    @Test
    void theBlockLastsUntilTheOldestFailureLeavesTheWindow() {
        fail("ana", "10.0.0.1", 4);
        clock.advance(Duration.ofMinutes(10));
        fail("ana", "10.0.0.1", 1);

        clock.advance(Duration.ofMinutes(6));

        // the first four failures are now 16 minutes old; only the last one counts
        assertThatCode(() -> limiter.checkAllowed("ana", "10.0.0.1")).doesNotThrowAnyException();
    }

    @Test
    void aSuccessfulLoginClearsTheUsernameCounter() {
        fail("ana", "10.0.0.1", 4);

        limiter.recordSuccess("ana");

        // the address keeps its own count, so the next failures come from another address
        fail("ana", "10.0.0.2", 4);
        assertThatCode(() -> limiter.checkAllowed("ana", "10.0.0.2")).doesNotThrowAnyException();
    }

    @Test
    void purgeForgetsEntriesWhoseFailuresAllExpired() {
        fail("ana", "10.0.0.1", 2);
        clock.advance(Duration.ofMinutes(20));
        fail("bruno", "10.0.0.2", 1);

        int purged = limiter.purgeExpired();

        assertThat(purged).isEqualTo(2);
        assertThat(limiter.purgeExpired()).isZero();
    }
}
