package pt.ua.juryflow.audit;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import pt.ua.juryflow.PostgresIntegrationTest;

/** {@code juryflow.audit.retention-days} (the AUDIT_RETENTION_DAYS variable) changes what the job keeps. */
@TestPropertySource(properties = "juryflow.audit.retention-days=30")
class AuditRetentionConfiguredIT extends PostgresIntegrationTest {

    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private AuditRetentionJob job;
    @Autowired
    private AuditProperties properties;

    private String insert(int daysOld) {
        String username = "cfg-" + UUID.randomUUID().toString().substring(0, 8);
        jdbc.update("insert into auth_events (user_id, username, success, failure_reason, address, created_at) "
                + "values (null, ?, false, 'WRONG_PASSWORD', '10.0.0.2', now() - (? * interval '1 day'))", username, daysOld);
        return username;
    }

    private int count(String username) {
        return jdbc.queryForObject("select count(*) from auth_events where username = ?", Integer.class, username);
    }

    @Test
    void aShorterRetentionDeletesWhatTheDefaultWouldKeep() {
        assertThat(properties.retentionDays()).isEqualTo(30);
        String fortyDays = insert(40);
        String twentyDays = insert(20);

        job.purge();

        assertThat(count(fortyDays)).isZero();
        assertThat(count(twentyDays)).isEqualTo(1);
    }
}
