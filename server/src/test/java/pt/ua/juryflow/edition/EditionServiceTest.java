package pt.ua.juryflow.edition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.common.error.ConflictException;
import pt.ua.juryflow.common.error.ForbiddenException;
import pt.ua.juryflow.common.error.NotFoundException;
import pt.ua.juryflow.edition.dto.EditionRequest;
import pt.ua.juryflow.user.Role;

@ExtendWith(MockitoExtension.class)
class EditionServiceTest {

    private final AuthenticatedUser admin = new AuthenticatedUser(1L, "admin", Role.PROFESSOR, true, 1L);
    private final AuthenticatedUser student = new AuthenticatedUser(3L, "stu", Role.STUDENT, false, 3L);

    @Mock
    private CourseRepository courseRepository;
    @Mock
    private EditionRepository editionRepository;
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
}
