package pt.ua.juryflow.auth;

import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Removes tokens that can no longer be used, and forgets old login failures. */
@Component
public class TokenCleanupJob {

    private static final Logger log = LoggerFactory.getLogger(TokenCleanupJob.class);

    private final AuthTokenRepository authTokenRepository;
    private final LoginRateLimiter rateLimiter;
    private final Clock clock;

    public TokenCleanupJob(AuthTokenRepository authTokenRepository, LoginRateLimiter rateLimiter, Clock clock) {
        this.authTokenRepository = authTokenRepository;
        this.rateLimiter = rateLimiter;
        this.clock = clock;
    }

    @Scheduled(cron = "${juryflow.auth.cleanup-cron:0 17 3 * * *}")
    @Transactional
    public int cleanUp() {
        int removed = authTokenRepository.deleteExpiredOrRevoked(clock.instant());
        int forgotten = rateLimiter.purgeExpired();
        if (removed > 0 || forgotten > 0) {
            log.info("Removed {} unusable tokens and {} stale login-failure entries", removed, forgotten);
        }
        return removed;
    }
}
