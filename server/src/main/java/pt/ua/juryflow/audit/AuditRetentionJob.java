package pt.ua.juryflow.audit;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Deletes login audit rows older than the retention period. The only code that deletes from {@code auth_events}. */
@Component
public class AuditRetentionJob {

    private static final Logger log = LoggerFactory.getLogger(AuditRetentionJob.class);

    private final AuthEventRepository repository;
    private final AuditProperties properties;
    private final Clock clock;

    public AuditRetentionJob(AuthEventRepository repository, AuditProperties properties, Clock clock) {
        this.repository = repository;
        this.properties = properties;
        this.clock = clock;
    }

    @Scheduled(cron = "${juryflow.audit.purge-cron:0 43 3 * * *}")
    @Transactional
    public int purge() {
        Instant cutoff = clock.instant().minus(Duration.ofDays(properties.retentionDays()));
        // lets the delete trigger of auth_events pass, for this transaction only
        repository.allowPurgeInThisTransaction();
        int removed = repository.deleteOlderThan(cutoff);
        if (removed > 0) {
            log.info("Removed {} login audit rows older than {} days (before {})", removed, properties.retentionDays(), cutoff);
        }
        return removed;
    }
}
