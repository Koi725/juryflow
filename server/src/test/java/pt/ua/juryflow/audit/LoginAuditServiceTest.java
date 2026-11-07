package pt.ua.juryflow.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.common.error.BadRequestException;
import pt.ua.juryflow.common.error.ForbiddenException;
import pt.ua.juryflow.user.Role;

@ExtendWith(MockitoExtension.class)
class LoginAuditServiceTest {

    private static final Instant NOW = Instant.parse("2026-03-01T09:00:00Z");

    private final AuthenticatedUser admin = new AuthenticatedUser(1L, "admin", Role.PROFESSOR, true, 1L);
    private final AuthenticatedUser professor = new AuthenticatedUser(2L, "prof", Role.PROFESSOR, false, 2L);

    @Mock
    private AuthEventRepository repository;

    private LoginAuditService service() {
        return new LoginAuditService(repository, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void recordsTheOutcomeAddressAndTime() {
        service().recordFailure(5L, "ana", FailureReason.WRONG_PASSWORD, "10.0.0.9");
        service().recordSuccess(5L, "ana", "10.0.0.9");

        ArgumentCaptor<AuthEvent> saved = ArgumentCaptor.forClass(AuthEvent.class);
        verify(repository, org.mockito.Mockito.times(2)).save(saved.capture());
        AuthEvent failed = saved.getAllValues().get(0);
        assertThat(failed.isSuccess()).isFalse();
        assertThat(failed.getFailureReason()).isEqualTo("WRONG_PASSWORD");
        assertThat(failed.getUserId()).isEqualTo(5L);
        assertThat(failed.getAddress()).isEqualTo("10.0.0.9");
        assertThat(failed.getCreatedAt()).isEqualTo(NOW);
        AuthEvent ok = saved.getAllValues().get(1);
        assertThat(ok.isSuccess()).isTrue();
        assertThat(ok.getFailureReason()).isNull();
    }

    @Test
    void aFailureToWriteTheAuditRowDoesNotBreakTheLogin() {
        doThrow(new DataAccessResourceFailureException("db down")).when(repository).save(any());

        assertThatCode(() -> service().recordSuccess(5L, "ana", "10.0.0.9")).doesNotThrowAnyException();
    }

    @Test
    void overlongTextIsCutToTheColumnSizes() {
        AuthEvent event = AuthEvent.failed(null, "x".repeat(500), FailureReason.UNKNOWN_USER, "9".repeat(100), NOW);

        assertThat(event.getUsername()).hasSize(100);
        assertThat(event.getAddress()).hasSize(45);
    }

    @Test
    void onlyAdminsReadTheLogAndPagingIsChecked() {
        assertThatThrownBy(() -> service().list(professor, 0, 20)).isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(repository);
        assertThatThrownBy(() -> service().list(admin, -1, 20)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service().list(admin, 0, 0)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service().list(admin, 0, 101)).isInstanceOf(BadRequestException.class);
    }

    @Test
    void listsPagesNewestFirst() {
        AuthEvent event = AuthEvent.succeeded(5L, "ana", "10.0.0.9", NOW);
        when(repository.findAllByOrderByCreatedAtDescIdDesc(PageRequest.of(0, 20)))
                .thenReturn(new PageImpl<>(List.of(event), PageRequest.of(0, 20), 1));

        var page = service().list(admin, 0, 20);

        assertThat(page.items()).hasSize(1);
        assertThat(page.items().get(0).username()).isEqualTo("ana");
        assertThat(page.items().get(0).at()).isEqualTo(NOW);
        assertThat(page.totalElements()).isEqualTo(1);
    }
}
