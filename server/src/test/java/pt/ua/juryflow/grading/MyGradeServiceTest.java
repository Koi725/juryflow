package pt.ua.juryflow.grading;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.common.error.ConflictException;
import pt.ua.juryflow.common.error.ForbiddenException;
import pt.ua.juryflow.edition.Course;
import pt.ua.juryflow.edition.Edition;
import pt.ua.juryflow.project.Project;
import pt.ua.juryflow.project.ProjectAccess;
import pt.ua.juryflow.project.ProjectEventRepository;
import pt.ua.juryflow.project.WorkflowState;
import pt.ua.juryflow.user.Role;
import pt.ua.juryflow.user.User;

@ExtendWith(MockitoExtension.class)
class MyGradeServiceTest {

    private static final Instant CLOSED_AT = Instant.parse("2026-07-01T10:00:00Z");

    private final AuthenticatedUser ana = new AuthenticatedUser(21L, "ana", Role.STUDENT, false, 1L);
    private final AuthenticatedUser outsider = new AuthenticatedUser(99L, "out", Role.STUDENT, false, 2L);
    private final AuthenticatedUser professor = new AuthenticatedUser(5L, "prof", Role.PROFESSOR, true, 3L);

    @Mock
    private ProjectAccess access;
    @Mock
    private FinalGradeRepository finalGradeRepository;
    @Mock
    private ProjectEventRepository eventRepository;
    @Mock
    private GradingService gradingService;
    @InjectMocks
    private MyGradeService service;

    private Project project(WorkflowState state) {
        User ana = student(21L, "ana");
        User bruno = student(22L, "bruno");
        Project project = Project.propose(new Edition(new Course("PRJ", "Project"), "2025/2026"), ana,
                "A theme", "A summary of the project work", List.of(ana, bruno));
        ReflectionTestUtils.setField(project, "id", 7L);
        ReflectionTestUtils.setField(project, "state", state);
        return project;
    }

    private static User student(long id, String username) {
        User user = User.student(username, "h", username, username + "@example.com", "n" + id);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    private static FinalGrade grade(long student, String value) {
        return new FinalGrade(7L, 1L, student, new BigDecimal(value), Map.of(5L, new BigDecimal(value)), CLOSED_AT);
    }

    @Test
    void aMemberSeesOnlyTheirOwnGradeOnceTheProjectIsClosed() {
        when(access.load(7L)).thenReturn(project(WorkflowState.CLOSED));
        when(finalGradeRepository.findByProjectId(7L)).thenReturn(List.of(grade(22L, "11.5"), grade(21L, "15.25")));
        when(eventRepository.findWhenEntered(7L, WorkflowState.CLOSED)).thenReturn(CLOSED_AT);
        when(gradingService.scale()).thenReturn(new GradeCalculator.Scale(BigDecimal.ZERO, new BigDecimal("20")));

        var response = service.get(ana, 7L);

        assertThat(response.studentId()).isEqualTo(21L);
        assertThat(response.finalGrade()).isEqualByComparingTo("15.25");
        assertThat(response.scale()).isEqualTo(20);
        assertThat(response.closedAt()).isEqualTo(CLOSED_AT);
    }

    @Test
    void nonMembersAndProfessorsAreForbidden() {
        when(access.load(7L)).thenReturn(project(WorkflowState.CLOSED));

        assertThatThrownBy(() -> service.get(outsider, 7L)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.get(professor, 7L)).isInstanceOf(ForbiddenException.class);
    }

    @Test
    void theGradeIsNotAvailableBeforeTheProjectIsClosed() {
        for (WorkflowState state : new WorkflowState[] {WorkflowState.DEFENDED, WorkflowState.GRADED, WorkflowState.IN_PROGRESS}) {
            when(access.load(7L)).thenReturn(project(state));

            assertThatThrownBy(() -> service.get(ana, 7L)).isInstanceOf(ConflictException.class)
                    .hasFieldOrPropertyWithValue("code", "GRADE_NOT_AVAILABLE");
        }
    }

    @Test
    void aClosedProjectWithoutAGradeForTheCallerIsNotAvailable() {
        when(access.load(7L)).thenReturn(project(WorkflowState.CLOSED));
        when(finalGradeRepository.findByProjectId(7L)).thenReturn(List.of(grade(22L, "11.5")));

        assertThatThrownBy(() -> service.get(ana, 7L)).isInstanceOf(ConflictException.class)
                .hasFieldOrPropertyWithValue("code", "GRADE_NOT_AVAILABLE");
    }
}
