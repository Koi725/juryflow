package pt.ua.juryflow.edition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.common.error.ForbiddenException;
import pt.ua.juryflow.common.error.NotFoundException;
import pt.ua.juryflow.edition.EditionComparisonRepository.Decisions;
import pt.ua.juryflow.edition.EditionComparisonRepository.EditionRow;
import pt.ua.juryflow.edition.EditionComparisonRepository.Grades;
import pt.ua.juryflow.edition.dto.EditionComparisonResponse;
import pt.ua.juryflow.project.WorkflowState;
import pt.ua.juryflow.user.Role;

@ExtendWith(MockitoExtension.class)
class EditionComparisonServiceTest {

    private final AuthenticatedUser professor = new AuthenticatedUser(2L, "prof", Role.PROFESSOR, false, 2L);
    private final AuthenticatedUser student = new AuthenticatedUser(3L, "stud", Role.STUDENT, false, 3L);

    @Mock
    private CourseRepository courseRepository;
    @Mock
    private EditionComparisonRepository repository;
    @InjectMocks
    private EditionComparisonService service;

    @Test
    void studentsAreRefusedBeforeAnythingIsRead() {
        assertThatThrownBy(() -> service.compare(student, 5L)).isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(courseRepository, repository);
    }

    @Test
    void anUnknownCourseIsNotFound() {
        when(courseRepository.existsById(5L)).thenReturn(false);

        assertThatThrownBy(() -> service.compare(professor, 5L)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void aCourseWithoutEditionsGivesAnEmptyList() {
        when(courseRepository.existsById(5L)).thenReturn(true);
        when(repository.editions(5L)).thenReturn(List.of());
        when(repository.studentCounts(5L)).thenReturn(Map.of());
        when(repository.projectCountsByState(5L)).thenReturn(Map.of());
        when(repository.decisions(5L)).thenReturn(Map.of());
        when(repository.finalGrades(5L)).thenReturn(Map.of());

        assertThat(service.compare(professor, 5L)).isEmpty();
    }

    @Test
    void anEmptyEditionHasZerosAndNulls() {
        EditionComparisonResponse r = EditionComparisonService.build(new EditionRow(1L, "2025/2026"), 0, null, null, null);

        assertThat(r.editionId()).isEqualTo(1L);
        assertThat(r.academicYear()).isEqualTo("2025/2026");
        assertThat(r.students()).isZero();
        assertThat(r.projects().total()).isZero();
        assertThat(r.projects().byState()).hasSize(WorkflowState.values().length).containsEntry("PROPOSED", 0L)
                .containsEntry("CLOSED", 0L);
        assertThat(r.approvalRate()).isZero();
        assertThat(r.averageDaysToApproval()).isNull();
        assertThat(r.averageFinalGrade()).isNull();
        assertThat(r.gradeDistribution()).extracting(EditionComparisonResponse.GradeBucket::label)
                .containsExactly("0–9.4", "9.5–13.4", "13.5–16.4", "16.5–20");
        assertThat(r.gradeDistribution()).extracting(EditionComparisonResponse.GradeBucket::count).containsOnly(0L);
    }

    @Test
    void figuresAreRoundedAndTotalsAddUp() {
        EditionComparisonResponse r = EditionComparisonService.build(
                new EditionRow(1L, "2025/2026"), 30,
                Map.of("GRADED", 4L, "REJECTED", 1L, "PROPOSED", 2L),
                new Decisions(3, 2, new BigDecimal("216000")),
                new Grades(4, new BigDecimal("14.3333333"), new long[] {0, 1, 2, 1}));

        assertThat(r.projects().total()).isEqualTo(7);
        assertThat(r.projects().byState()).containsEntry("GRADED", 4L).containsEntry("IN_PROGRESS", 0L);
        assertThat(r.approvalRate()).isEqualTo(0.6667);
        assertThat(r.averageDaysToApproval()).isEqualTo(2.5);
        assertThat(r.averageFinalGrade()).isEqualTo(14.33);
        assertThat(r.gradeDistribution()).extracting(EditionComparisonResponse.GradeBucket::count)
                .containsExactly(0L, 1L, 2L, 1L);
    }

    @Test
    void onlyRejectionsGiveAZeroRateAndNoDays() {
        EditionComparisonResponse r = EditionComparisonService.build(
                new EditionRow(1L, "2025/2026"), 5, Map.of("REJECTED", 2L), new Decisions(2, 0, null), null);

        assertThat(r.approvalRate()).isZero();
        assertThat(r.averageDaysToApproval()).isNull();
    }

    @Test
    void editionsKeepTheOrderOfTheRepository() {
        when(courseRepository.existsById(5L)).thenReturn(true);
        when(repository.editions(5L)).thenReturn(List.of(new EditionRow(9L, "2023/2024"), new EditionRow(4L, "2024/2025")));
        when(repository.studentCounts(5L)).thenReturn(Map.of(4L, 12L));
        when(repository.projectCountsByState(5L)).thenReturn(Map.of());
        when(repository.decisions(5L)).thenReturn(Map.of());
        when(repository.finalGrades(5L)).thenReturn(Map.of());

        List<EditionComparisonResponse> result = service.compare(professor, 5L);

        assertThat(result).extracting(EditionComparisonResponse::editionId).containsExactly(9L, 4L);
        assertThat(result).extracting(EditionComparisonResponse::students).containsExactly(0L, 12L);
    }
}
