package pt.ua.juryflow.edition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import pt.ua.juryflow.audit.AdminChangeKind;
import pt.ua.juryflow.audit.AdminChangeRecorder;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.common.error.ConflictException;
import pt.ua.juryflow.common.error.ForbiddenException;
import pt.ua.juryflow.common.error.NotFoundException;
import pt.ua.juryflow.criterion.CriterionRepository;
import pt.ua.juryflow.deliverable.DeliverableFileRepository;
import pt.ua.juryflow.edition.dto.EditionRequest;
import pt.ua.juryflow.milestone.MilestoneRepository;
import pt.ua.juryflow.project.ProjectRepository;
import org.mockito.InOrder;
import org.mockito.Mockito;
import pt.ua.juryflow.user.Role;

@ExtendWith(MockitoExtension.class)
class EditionServiceTest {

    private final AuthenticatedUser admin = new AuthenticatedUser(1L, "admin", Role.PROFESSOR, true, 1L);
    private final AuthenticatedUser student = new AuthenticatedUser(3L, "stu", Role.STUDENT, false, 3L);

    @Mock
    private CourseRepository courseRepository;
    @Mock
    private EditionRepository editionRepository;
    @Mock
    private EditionEnrolmentRepository enrolmentRepository;
    @Mock
    private ProjectRepository projectRepository;
    @Mock
    private DeliverableFileRepository deliverableRepository;
    @Mock
    private MilestoneRepository milestoneRepository;
    @Mock
    private CriterionRepository criterionRepository;
    @Mock
    private AdminChangeRecorder recorder;
    @InjectMocks
    private EditionService service;

    private Course course() {
        Course course = new Course("PRJ", "Project");
        ReflectionTestUtils.setField(course, "id", 4L);
        return course;
    }

    @Test
    void createsAnEditionForTheCourse() {
        when(courseRepository.findById(4L)).thenReturn(Optional.of(course()));
        when(editionRepository.save(any(Edition.class))).thenAnswer(call -> call.getArgument(0));

        var response = service.create(admin, 4L, new EditionRequest("2025/2026"));

        assertThat(response.courseId()).isEqualTo(4L);
        assertThat(response.courseCode()).isEqualTo("PRJ");
        assertThat(response.academicYear()).isEqualTo("2025/2026");
    }

    @Test
    void sameCourseAndYearIsAConflict() {
        when(courseRepository.findById(4L)).thenReturn(Optional.of(course()));
        when(editionRepository.existsByCourseIdAndAcademicYear(4L, "2025/2026")).thenReturn(true);

        assertThatThrownBy(() -> service.create(admin, 4L, new EditionRequest("2025/2026")))
                .isInstanceOf(ConflictException.class);
        verify(editionRepository, never()).save(any());
    }

    @Test
    void unknownCourseIsNotFound() {
        when(courseRepository.findById(4L)).thenReturn(Optional.empty());
        when(courseRepository.existsById(4L)).thenReturn(false);

        assertThatThrownBy(() -> service.create(admin, 4L, new EditionRequest("2025/2026")))
                .isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.listForCourse(admin, 4L)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void unknownEditionIsNotFound() {
        when(editionRepository.findById(8L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(admin, 8L)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void nonAdminsAreRefused() {
        assertThatThrownBy(() -> service.create(student, 4L, new EditionRequest("2025/2026"))).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.listForCourse(student, 4L)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.get(student, 8L)).isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(courseRepository, editionRepository);
    }

    private Edition edition() {
        Edition edition = new Edition(course(), "2025/2026");
        ReflectionTestUtils.setField(edition, "id", 9L);
        return edition;
    }

    @Test
    void updateCorrectsTheAcademicYear() {
        Edition edition = edition();
        when(editionRepository.findById(9L)).thenReturn(Optional.of(edition));

        var response = service.update(admin, 9L, new EditionRequest(" 2026/2027 "));

        assertThat(response.academicYear()).isEqualTo("2026/2027");
        assertThat(edition.getAcademicYear()).isEqualTo("2026/2027");
    }

    @Test
    void updateRefusesAYearTheCourseAlreadyHas() {
        Edition edition = edition();
        when(editionRepository.findById(9L)).thenReturn(Optional.of(edition));
        when(editionRepository.existsByCourseIdAndAcademicYearAndIdNot(4L, "2026/2027", 9L)).thenReturn(true);

        assertThatThrownBy(() -> service.update(admin, 9L, new EditionRequest("2026/2027")))
                .isInstanceOf(ConflictException.class);
        assertThat(edition.getAcademicYear()).isEqualTo("2025/2026");
    }

    @Test
    void updateAndDeleteNeedAnAdminAndAnExistingEdition() {
        assertThatThrownBy(() -> service.update(student, 9L, new EditionRequest("2026/2027")))
                .isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.delete(student, 9L)).isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(editionRepository);

        when(editionRepository.findById(9L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.update(admin, 9L, new EditionRequest("2026/2027")))
                .isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.delete(admin, 9L)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void deleteRemovesAnUnusedEditionWithItsMilestonesAndCriteria() {
        Edition edition = edition();
        when(editionRepository.findById(9L)).thenReturn(Optional.of(edition));

        service.delete(admin, 9L);

        InOrder order = Mockito.inOrder(criterionRepository, milestoneRepository, editionRepository);
        order.verify(criterionRepository).deleteByEditionId(9L);
        order.verify(milestoneRepository).deleteByEditionId(9L);
        order.verify(editionRepository).delete(edition);
    }

    @Test
    void deleteIsRefusedWhenTheEditionHasEnrolmentsProjectsOrSubmittedFiles() {
        when(editionRepository.findById(9L)).thenReturn(Optional.of(edition()));

        when(enrolmentRepository.existsByEditionId(9L)).thenReturn(true);
        assertNotEmpty();
        when(enrolmentRepository.existsByEditionId(9L)).thenReturn(false);
        when(projectRepository.existsByEditionId(9L)).thenReturn(true);
        assertNotEmpty();
        when(projectRepository.existsByEditionId(9L)).thenReturn(false);
        when(deliverableRepository.existsForEdition(9L)).thenReturn(true);
        assertNotEmpty();

        verify(editionRepository, never()).delete(any());
        verify(milestoneRepository, never()).deleteByEditionId(any());
        verify(criterionRepository, never()).deleteByEditionId(any());
    }

    @Test
    void createRecordsOneEntryWithTheActor() {
        when(courseRepository.findById(4L)).thenReturn(Optional.of(course()));
        when(editionRepository.save(any(Edition.class))).thenAnswer(call -> {
            Edition saved = call.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 9L);
            return saved;
        });

        service.create(admin, 4L, new EditionRequest("2025/2026"));

        verify(recorder).record(eq(admin), eq(AdminChangeKind.EDITION_CREATED), eq("EDITION"), eq(9L),
                eq("PRJ 2025/2026"), contains("2025/2026"));
        verifyNoMoreInteractions(recorder);
    }

    @Test
    void updateRecordsBeforeAndAfter() {
        when(editionRepository.findById(9L)).thenReturn(Optional.of(edition()));

        service.update(admin, 9L, new EditionRequest("2026/2027"));

        verify(recorder).record(eq(admin), eq(AdminChangeKind.EDITION_UPDATED), eq("EDITION"), eq(9L),
                eq("PRJ 2026/2027"), eq("Academic year: 2025/2026 -> 2026/2027"));
        verifyNoMoreInteractions(recorder);
    }

    @Test
    void deleteRecordsOneEntry() {
        when(editionRepository.findById(9L)).thenReturn(Optional.of(edition()));

        service.delete(admin, 9L);

        verify(recorder).record(eq(admin), eq(AdminChangeKind.EDITION_DELETED), eq("EDITION"), eq(9L),
                eq("PRJ 2025/2026"), any());
        verifyNoMoreInteractions(recorder);
    }

    @Test
    void failedEditionChangesRecordNothing() {
        // create: unknown course, then duplicate year
        when(courseRepository.findById(4L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.create(admin, 4L, new EditionRequest("2025/2026")))
                .isInstanceOf(NotFoundException.class);
        when(courseRepository.findById(4L)).thenReturn(Optional.of(course()));
        when(editionRepository.existsByCourseIdAndAcademicYear(4L, "2025/2026")).thenReturn(true);
        assertThatThrownBy(() -> service.create(admin, 4L, new EditionRequest("2025/2026")))
                .isInstanceOf(ConflictException.class);

        // update: duplicate year, then unknown edition
        when(editionRepository.findById(9L)).thenReturn(Optional.of(edition()));
        when(editionRepository.existsByCourseIdAndAcademicYearAndIdNot(4L, "2026/2027", 9L)).thenReturn(true);
        assertThatThrownBy(() -> service.update(admin, 9L, new EditionRequest("2026/2027")))
                .isInstanceOf(ConflictException.class);

        // delete: edition in use
        when(enrolmentRepository.existsByEditionId(9L)).thenReturn(true);
        assertThatThrownBy(() -> service.delete(admin, 9L)).isInstanceOf(ConflictException.class);

        // not an admin
        assertThatThrownBy(() -> service.create(student, 4L, new EditionRequest("2025/2026")))
                .isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.update(student, 9L, new EditionRequest("2026/2027")))
                .isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.delete(student, 9L)).isInstanceOf(ForbiddenException.class);

        verifyNoInteractions(recorder);
    }

    private void assertNotEmpty() {
        assertThatThrownBy(() -> service.delete(admin, 9L)).isInstanceOf(ConflictException.class)
                .hasFieldOrPropertyWithValue("code", "EDITION_NOT_EMPTY");
    }
}
