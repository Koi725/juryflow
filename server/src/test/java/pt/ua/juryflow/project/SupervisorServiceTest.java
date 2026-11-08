package pt.ua.juryflow.project;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.common.error.ConflictException;
import pt.ua.juryflow.common.error.ForbiddenException;
import pt.ua.juryflow.common.error.NotFoundException;
import pt.ua.juryflow.common.error.ValidationFailedException;
import pt.ua.juryflow.edition.Course;
import pt.ua.juryflow.edition.Edition;
import pt.ua.juryflow.user.Role;
import pt.ua.juryflow.user.User;
import pt.ua.juryflow.user.UserRepository;

@ExtendWith(MockitoExtension.class)
class SupervisorServiceTest {

    private final AuthenticatedUser admin = new AuthenticatedUser(1L, "admin", Role.PROFESSOR, true, 1L);
    private final AuthenticatedUser professor = new AuthenticatedUser(2L, "prof", Role.PROFESSOR, false, 2L);
    private final AuthenticatedUser student = new AuthenticatedUser(3L, "stu", Role.STUDENT, false, 3L);

    @Mock
    private ProjectAccess access;
    @Mock
    private ProjectWorkflowService workflow;
    @Mock
    private UserRepository userRepository;
    @InjectMocks
    private SupervisorService service;

    private static User professor(long id, String name, boolean active) {
        User user = User.professor("p" + id, "h", name, "p" + id + "@example.com");
        ReflectionTestUtils.setField(user, "id", id);
        if (!active) {
            user.deactivate();
        }
        return user;
    }

    private Project projectIn(WorkflowState state, User supervisor) {
        User s1 = User.student("s1", "h", "S One", "s1@example.com", "1");
        User s2 = User.student("s2", "h", "S Two", "s2@example.com", "2");
        Edition edition = new Edition(new Course("PRJ", "Project"), "2025/2026");
        Project project = Project.propose(edition, s1, "A theme", "A summary of the project work", List.of(s1, s2));
        ReflectionTestUtils.setField(project, "id", 7L);
        ReflectionTestUtils.setField(project, "state", state);
        ReflectionTestUtils.setField(project, "supervisor", supervisor);
        return project;
    }

    @ParameterizedTest
    @EnumSource(value = WorkflowState.class, names = {"SUPERVISOR_ASSIGNED", "IN_PROGRESS", "FINAL_SUBMITTED"})
    void theSupervisorCanBeReplacedBeforeTheDefenceIsScheduled(WorkflowState state) {
        User old = professor(10, "Old Super", true);
        User next = professor(11, "New Super", true);
        Project project = projectIn(state, old);
        when(access.loadForUpdate(7L)).thenReturn(project);
        when(userRepository.findById(11L)).thenReturn(Optional.of(next));
        User actor = professor(1, "Admin", true);
        when(userRepository.getReferenceById(1L)).thenReturn(actor);

        var response = service.reassign(admin, 7L, 11L);

        assertThat(project.getSupervisor()).isSameAs(next);
        assertThat(response.supervisor().id()).isEqualTo(11L);
        verify(workflow).recordAction(project, actor, "SUPERVISOR_REASSIGNED",
                "from Old Super (#10) to New Super (#11)");
    }

    @ParameterizedTest
    @EnumSource(value = WorkflowState.class, names = {
            "PROPOSED", "UNDER_EVALUATION", "CHANGES_REQUESTED", "REJECTED", "APPROVED",
            "DEFENCE_SCHEDULED", "DEFENDED", "GRADED", "CLOSED"})
    void everyOtherStateAnswersConflict(WorkflowState state) {
        Project project = projectIn(state, professor(10, "Old Super", true));
        when(access.loadForUpdate(7L)).thenReturn(project);

        assertThatThrownBy(() -> service.reassign(admin, 7L, 11L)).isInstanceOf(ConflictException.class)
                .hasFieldOrPropertyWithValue("code", "SUPERVISOR_CHANGE_NOT_ALLOWED");
        verify(workflow, never()).recordAction(any(), any(), any(), any());
    }

    @Test
    void onlyAnAdminMayChangeTheSupervisor() {
        assertThatThrownBy(() -> service.reassign(professor, 7L, 11L)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.reassign(student, 7L, 11L)).isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(access, workflow, userRepository);
    }

    @Test
    void anUnknownProjectIsNotFound() {
        when(access.loadForUpdate(7L)).thenThrow(new NotFoundException("Project not found"));

        assertThatThrownBy(() -> service.reassign(admin, 7L, 11L)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void theTargetMustBeAnActiveProfessor() {
        Project project = projectIn(WorkflowState.IN_PROGRESS, professor(10, "Old Super", true));
        when(access.loadForUpdate(7L)).thenReturn(project);
        User student = User.student("s9", "h", "S Nine", "s9@example.com", "9");
        ReflectionTestUtils.setField(student, "id", 12L);
        when(userRepository.findById(11L)).thenReturn(Optional.of(professor(11, "Gone", false)));
        when(userRepository.findById(12L)).thenReturn(Optional.of(student));
        when(userRepository.findById(13L)).thenReturn(Optional.empty());

        for (long target : new long[] {11, 12, 13}) {
            assertThatThrownBy(() -> service.reassign(admin, 7L, target)).isInstanceOf(ValidationFailedException.class);
        }
        verify(workflow, never()).recordAction(any(), any(), any(), any());
    }

    @Test
    void theSameSupervisorIsRefused() {
        User old = professor(10, "Old Super", true);
        Project project = projectIn(WorkflowState.IN_PROGRESS, old);
        when(access.loadForUpdate(7L)).thenReturn(project);
        when(userRepository.findById(10L)).thenReturn(Optional.of(old));

        assertThatThrownBy(() -> service.reassign(admin, 7L, 10L)).isInstanceOf(ValidationFailedException.class);
        verify(workflow, never()).recordAction(any(), any(), any(), any());
    }
}
