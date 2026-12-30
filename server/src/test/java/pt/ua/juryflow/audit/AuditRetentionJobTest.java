package pt.ua.juryflow.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

class AuditRetentionJobTest {

    private static final Instant NOW = Instant.parse("2026-11-08T10:00:00Z");
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    private final AuthEventRepository repository = mock(AuthEventRepository.class);

    private final AdminChangeRepository changeRepository = mock(AdminChangeRepository.class);

    @Test
    void deletesRowsOlderThanTheRetentionPeriodAfterSwitchingOnThePurgeSetting() {
        when(repository.deleteOlderThan(Instant.parse("2025-11-08T10:00:00Z"))).thenReturn(7);

        int removed = new AuditRetentionJob(repository, changeRepository, new AuditProperties(365), clock).purge();

        assertThat(removed).isEqualTo(7);
        InOrder order = inOrder(repository, changeRepository);
        order.verify(repository).allowPurgeInThisTransaction();
        order.verify(repository).deleteOlderThan(Instant.parse("2025-11-08T10:00:00Z"));
        order.verify(changeRepository).deleteOlderThan(Instant.parse("2025-11-08T10:00:00Z"));
    }

    @Test
    void alsoDeletesOldAdminChangesWithTheSameCutoffAndCountsBothTables() {
        when(repository.deleteOlderThan(Instant.parse("2025-11-08T10:00:00Z"))).thenReturn(3);
        when(changeRepository.deleteOlderThan(Instant.parse("2025-11-08T10:00:00Z"))).thenReturn(4);

        int removed = new AuditRetentionJob(repository, changeRepository, new AuditProperties(365), clock).purge();

        assertThat(removed).isEqualTo(7);
        verify(changeRepository).deleteOlderThan(Instant.parse("2025-11-08T10:00:00Z"));
    }

    @Test
    void theCutoffFollowsTheConfiguredNumberOfDays() {
        new AuditRetentionJob(repository, changeRepository, new AuditProperties(30), clock).purge();

        verify(repository).deleteOlderThan(Instant.parse("2026-10-09T10:00:00Z"));
        verify(changeRepository).deleteOlderThan(Instant.parse("2026-10-09T10:00:00Z"));
        verify(repository, never()).deleteOlderThan(Instant.parse("2025-11-08T10:00:00Z"));
        verify(changeRepository, never()).deleteOlderThan(Instant.parse("2025-11-08T10:00:00Z"));
    }

    @Test
    void theDefaultRetentionIs365Days() {
        AuditProperties bound = new Binder(new MapConfigurationPropertySource(Map.of()))
                .bindOrCreate("juryflow.audit", AuditProperties.class);

        assertThat(bound.retentionDays()).isEqualTo(365);
    }

    @Test
    void theConfiguredValueIsBound() {
        AuditProperties bound = new Binder(new MapConfigurationPropertySource(Map.of("juryflow.audit.retention-days", "90")))
                .bindOrCreate("juryflow.audit", AuditProperties.class);

        assertThat(bound.retentionDays()).isEqualTo(90);
    }

    @Test
    void aRetentionOfLessThanOneDayIsRefused() {
        assertThatThrownBy(() -> new AuditProperties(0)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("AUDIT_RETENTION_DAYS");
        assertThatThrownBy(() -> new AuditProperties(-5)).isInstanceOf(IllegalArgumentException.class);
    }
}
