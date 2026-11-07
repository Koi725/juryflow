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
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.common.error.ConflictException;
import pt.ua.juryflow.common.error.ForbiddenException;
import pt.ua.juryflow.common.error.NotFoundException;
import pt.ua.juryflow.edition.dto.CourseRequest;
import pt.ua.juryflow.user.Role;

@ExtendWith(MockitoExtension.class)
class CourseServiceTest {

    private final AuthenticatedUser admin = new AuthenticatedUser(1L, "admin", Role.PROFESSOR, true, 1L);
    private final AuthenticatedUser professor = new AuthenticatedUser(2L, "prof", Role.PROFESSOR, false, 2L);

    @Mock
    private CourseRepository courseRepository;
    @InjectMocks
    private CourseService service;

    @Test
    void createsACourseWithATrimmedCode() {
        when(courseRepository.save(any(Course.class))).thenAnswer(call -> call.getArgument(0));

        var response = service.create(admin, new CourseRequest(" PRJ ", "Project"));

        assertThat(response.code()).isEqualTo("PRJ");
        assertThat(response.name()).isEqualTo("Project");
    }

    @Test
    void duplicateCodeIsRejected() {
        when(courseRepository.existsByCodeIgnoreCase("PRJ")).thenReturn(true);

        assertThatThrownBy(() -> service.create(admin, new CourseRequest("PRJ", "Project")))
                .isInstanceOf(ConflictException.class);
        verify(courseRepository, never()).save(any());
    }

    @Test
    void updateChangesCodeAndNameButRejectsAnotherCoursesCode() {
        Course course = new Course("OLD", "Old name");
        when(courseRepository.findById(5L)).thenReturn(Optional.of(course));

        var response = service.update(admin, 5L, new CourseRequest("NEW", "New name"));
        assertThat(response.code()).isEqualTo("NEW");
        assertThat(course.getName()).isEqualTo("New name");

        when(courseRepository.existsByCodeIgnoreCaseAndIdNot("TAKEN", 5L)).thenReturn(true);
        assertThatThrownBy(() -> service.update(admin, 5L, new CourseRequest("TAKEN", "x")))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void unknownCourseIsNotFound() {
        when(courseRepository.findById(5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(admin, 5L)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.update(admin, 5L, new CourseRequest("A", "B"))).isInstanceOf(NotFoundException.class);
    }

    @Test
    void nonAdminsAreRefusedBeforeAnythingIsRead() {
        assertThatThrownBy(() -> service.create(professor, new CourseRequest("A", "B"))).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.list(professor)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.get(professor, 1L)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.update(professor, 1L, new CourseRequest("A", "B"))).isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(courseRepository);
    }
}
