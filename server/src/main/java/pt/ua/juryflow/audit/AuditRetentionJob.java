package pt.ua.juryflow.audit;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Deletes login audit rows and admin change rows older than the retention period. The only code that deletes from
 * {@code auth_events} and {@code admin_changes}.
 */
@Component
public class AuditRetentionJob {

    private static final Logger log = LoggerFactory.getLogger(AuditRetentionJob.class);

    private final AuthEventRepository repository;
    private final AdminChangeRepository changeRepository;
    private final AuditProperties properties;
    private final Clock clock;

    public AuditRetentionJob(AuthEventRepository repository, AdminChangeRepository changeRepository,
            AuditProperties properties, Clock clock) {
        this.repository = repository;
        this.changeRepository = changeRepository;
        this.properties = properties;
        this.clock = clock;
    }

    /** Returns the number of rows removed from both tables together. */
    @Scheduled(cron = "${juryflow.audit.purge-cron:0 43 3 * * *}")
    @Transactional
    public int purge() {
        Instant cutoff = clock.instant().minus(Duration.ofDays(properties.retentionDays()));
        // lets the delete triggers of both tables pass, for this transaction only
        repository.allowPurgeInThisTransaction();
        int removedLogins = repository.deleteOlderThan(cutoff);
        int removedChanges = changeRepository.deleteOlderThan(cutoff);
        if (removedLogins > 0) {
            log.info("Removed {} login audit rows older than {} days (before {})", removedLogins, properties.retentionDays(), cutoff);
        }
        if (removedChanges > 0) {
            log.info("Removed {} admin change rows older than {} days (before {})", removedChanges, properties.retentionDays(), cutoff);
        }
        return removedLogins + removedChanges;
    }
}
