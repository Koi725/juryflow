package pt.ua.juryflow.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.common.error.BadRequestException;
import pt.ua.juryflow.common.error.ForbiddenException;
import pt.ua.juryflow.user.Role;

class AdminChangeServiceTest {

    private static final Instant T1 = Instant.parse("2026-12-01T00:00:00Z");
    private static final Instant T2 = Instant.parse("2026-12-31T00:00:00Z");

    private final AdminChangeRepository repository = mock(AdminChangeRepository.class);
    private final AdminChangeService service = new AdminChangeService(repository);
    private final AuthenticatedUser admin = new AuthenticatedUser(1L, "admin", Role.PROFESSOR, true, 9L);
    private final AuthenticatedUser professor = new AuthenticatedUser(2L, "prof", Role.PROFESSOR, false, 10L);
    private final AuthenticatedUser student = new AuthenticatedUser(3L, "ana", Role.STUDENT, false, 11L);

    @Test
    void anAdminGetsAPageMappedToResponsesNewestFirst() {
        AdminChange change = AdminChange.of(1L, "admin", AdminChangeKind.USER_DEACTIVATED, "USER", 5L, "ana", "active -> inactive", T1);
        when(repository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(new PageImpl<>(List.of(change)));

        var page = service.list(admin, null, null, null, null, 0, 20);

        assertThat(page.items()).hasSize(1);
        assertThat(page.items().get(0).kind()).isEqualTo(AdminChangeKind.USER_DEACTIVATED);
        assertThat(page.items().get(0).actorUsername()).isEqualTo("admin");
        assertThat(page.items().get(0).summary()).isEqualTo("active -> inactive");
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findAll(any(Specification.class), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isZero();
        assertThat(pageable.getValue().getPageSize()).isEqualTo(20);
        assertThat(pageable.getValue().getSort().toString()).isEqualTo("occurredAt: DESC,id: DESC");
    }

    @Test
    void pageAndSizeArePassedOn() {
        when(repository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(Page.empty());

        service.list(admin, null, null, null, null, 3, 50);

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findAll(any(Specification.class), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isEqualTo(3);
        assertThat(pageable.getValue().getPageSize()).isEqualTo(50);
    }

    @Test
    void nonAdminsAreRefusedBeforeAnythingIsRead() {
        assertThatThrownBy(() -> service.list(professor, null, null, null, null, 0, 20)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.list(student, null, null, null, null, 0, 20)).isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(repository);
    }

    @Test
    void badPagingIsRefused() {
        assertThatThrownBy(() -> service.list(admin, null, null, null, null, -1, 20)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.list(admin, null, null, null, null, 0, 0)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.list(admin, null, null, null, null, 0, 101)).isInstanceOf(BadRequestException.class);
        verifyNoInteractions(repository);
    }

    @Test
    void aRangeThatEndsBeforeItStartsIsRefused() {
        assertThatThrownBy(() -> service.list(admin, null, null, T2, T1, 0, 20)).isInstanceOf(BadRequestException.class);
        verifyNoInteractions(repository);
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void theFilterAddsOnePredicatePerGivenCriterion() {
        Root<AdminChange> root = mock(Root.class);
        CriteriaBuilder cb = mock(CriteriaBuilder.class);
        Path actor = mock(Path.class);
        Path kind = mock(Path.class);
        Path at = mock(Path.class);
        when(root.get("actorId")).thenReturn(actor);
        when(root.get("kind")).thenReturn(kind);
        when(root.get("occurredAt")).thenReturn(at);
        Predicate p = mock(Predicate.class);
        when(cb.equal(any(), any(Object.class))).thenReturn(p);
        when(cb.greaterThanOrEqualTo(any(Path.class), any(Instant.class))).thenReturn(p);
        when(cb.lessThanOrEqualTo(any(Path.class), any(Instant.class))).thenReturn(p);

        AdminChangeService.filter(7L, AdminChangeKind.PASSWORD_RESET, T1, T2).toPredicate(root, null, cb);

        verify(cb).equal(actor, 7L);
        verify(cb).equal(kind, AdminChangeKind.PASSWORD_RESET);
        verify(cb).greaterThanOrEqualTo(at, T1);
        verify(cb).lessThanOrEqualTo(at, T2);
        verify(cb).and(any(Predicate[].class));
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void withoutFiltersNoConditionIsAdded() {
        Root<AdminChange> root = mock(Root.class);
        CriteriaBuilder cb = mock(CriteriaBuilder.class);

        AdminChangeService.filter(null, null, null, null).toPredicate(root, null, cb);

        verify(cb).and(new Predicate[0]);
        verifyNoInteractions(root);
    }
}
