package pt.ua.juryflow.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import pt.ua.juryflow.PostgresIntegrationTest;

/** The purge job against a real PostgreSQL: old rows go, recent rows stay, and the append-only trigger still holds. */
class AuditRetentionIT extends PostgresIntegrationTest {

    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private AuditRetentionJob job;
    @Autowired
    private AuditProperties properties;

    private String insert(int daysOld) {
        String username = "old-" + UUID.randomUUID().toString().substring(0, 8);
        jdbc.update("insert into auth_events (user_id, username, success, failure_reason, address, created_at) "
                + "values (null, ?, false, 'WRONG_PASSWORD', '10.0.0.1', now() - (? * interval '1 day'))", username, daysOld);
        return username;
    }

    private int count(String username) {
        return jdbc.queryForObject("select count(*) from auth_events where username = ?", Integer.class, username);
    }

    @Test
    void theDefaultRetentionIsOneYear() {
        assertThat(properties.retentionDays()).isEqualTo(365);
    }

    @Test
    void rowsOlderThanTheRetentionPeriodAreDeletedAndNewerRowsStay() {
        String ancient = insert(800);
        String justOver = insert(366);
        String justInside = insert(364);
        String recent = insert(0);

        int removed = job.purge();

        assertThat(removed).isGreaterThanOrEqualTo(2);
        assertThat(count(ancient)).isZero();
        assertThat(count(justOver)).isZero();
        assertThat(count(justInside)).isEqualTo(1);
        assertThat(count(recent)).isEqualTo(1);
    }

    @Test
    void thePurgeDoesNotOpenTheTableToOtherDeletesOrToUpdates() {
        String old = insert(500);
        String recent = insert(1);
        job.purge();

        // a plain DELETE, outside the job's transaction, is still refused
        assertThatThrownBy(() -> jdbc.update("delete from auth_events where username = ?", recent))
                .hasMessageContaining("append-only");
        assertThatThrownBy(() -> jdbc.update("update auth_events set success = true where username = ?", recent))
                .hasMessageContaining("append-only");
        assertThat(count(old)).isZero();
        assertThat(count(recent)).isEqualTo(1);
    }

    @Test
    void anUpdateIsRefusedEvenInsideATransactionThatSwitchedThePurgeOn() {
        String recent = insert(1);

        assertThatThrownBy(() -> jdbc.execute((java.sql.Connection connection) -> {
            connection.setAutoCommit(false);
            try (var statement = connection.createStatement()) {
                statement.execute("select set_config('juryflow.audit_purge', 'on', true)");
                statement.execute("update auth_events set success = true where username = '" + recent + "'");
            } finally {
                connection.rollback();
                connection.setAutoCommit(true);
            }
            return null;
        })).hasMessageContaining("append-only");
    }
}
