package pt.ua.juryflow.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.user.Role;

class AdminChangeRecorderTest {

    private static final Instant NOW = Instant.parse("2026-12-30T10:00:00Z");
    private final AdminChangeRepository repository = mock(AdminChangeRepository.class);
    private final AdminChangeRecorder recorder = new AdminChangeRecorder(repository, Clock.fixed(NOW, ZoneOffset.UTC));
    private final AuthenticatedUser admin = new AuthenticatedUser(1L, "admin", Role.PROFESSOR, true, 9L);

    @Test
    void savesOneRecordWithTheActorAndTheClockTime() {
        recorder.record(admin, AdminChangeKind.EDITION_DELETED, "EDITION", 4L, "2026/27", "deleted");

        ArgumentCaptor<AdminChange> saved = ArgumentCaptor.forClass(AdminChange.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getActorId()).isEqualTo(1L);
        assertThat(saved.getValue().getActorUsername()).isEqualTo("admin");
        assertThat(saved.getValue().getKind()).isEqualTo(AdminChangeKind.EDITION_DELETED);
        assertThat(saved.getValue().getTargetId()).isEqualTo(4L);
        assertThat(saved.getValue().getOccurredAt()).isEqualTo(NOW);
    }

    @Test
    void aTooLongSummaryIsShortenedInsteadOfFailingTheChange() {
        recorder.record(admin, AdminChangeKind.CRITERIA_CHANGED, "EDITION", 4L, null, "y".repeat(2000));

        ArgumentCaptor<AdminChange> saved = ArgumentCaptor.forClass(AdminChange.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getSummary()).hasSize(AdminChange.SUMMARY_MAX).endsWith("...");
    }

    @Test
    void aMissingActorIsRefusedAndNothingIsSaved() {
        assertThatThrownBy(() -> recorder.record(null, AdminChangeKind.USER_CREATED, "USER", 1L, null, "x"))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(repository);
    }
}
