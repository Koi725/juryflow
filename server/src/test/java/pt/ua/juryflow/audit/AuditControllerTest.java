package pt.ua.juryflow.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import pt.ua.juryflow.audit.dto.AdminChangeResponse;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.common.web.PageResponse;
import pt.ua.juryflow.user.Role;

class AuditControllerTest {

    private final LoginAuditService logins = mock(LoginAuditService.class);
    private final AdminChangeService changes = mock(AdminChangeService.class);
    private final AuditController controller = new AuditController(logins, changes);
    private final AuthenticatedUser admin = new AuthenticatedUser(1L, "admin", Role.PROFESSOR, true, 9L);

    @Test
    void changesDelegatesEveryFilterToTheService() {
        Instant from = Instant.parse("2026-12-01T00:00:00Z");
        Instant to = Instant.parse("2026-12-31T00:00:00Z");
        PageResponse<AdminChangeResponse> expected = new PageResponse<>(List.of(), 2, 10, 0, 0);
        when(changes.list(admin, 4L, AdminChangeKind.ADMIN_GRANTED, from, to, 2, 10)).thenReturn(expected);

        assertThat(controller.changes(admin, 4L, AdminChangeKind.ADMIN_GRANTED, from, to, 2, 10)).isSameAs(expected);
        verify(changes).list(admin, 4L, AdminChangeKind.ADMIN_GRANTED, from, to, 2, 10);
    }

    @Test
    void theControllerOffersOnlyReadEndpoints() {
        for (Method method : AuditController.class.getDeclaredMethods()) {
            assertThat(method.isAnnotationPresent(PostMapping.class)).isFalse();
            assertThat(method.isAnnotationPresent(PutMapping.class)).isFalse();
            assertThat(method.isAnnotationPresent(PatchMapping.class)).isFalse();
            assertThat(method.isAnnotationPresent(DeleteMapping.class)).isFalse();
        }
    }
}
