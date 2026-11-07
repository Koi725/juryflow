package pt.ua.juryflow.edition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.common.error.BadRequestException;
import pt.ua.juryflow.common.error.ForbiddenException;
import pt.ua.juryflow.common.error.NotFoundException;
import pt.ua.juryflow.edition.dto.EnrolRequest;
import pt.ua.juryflow.user.Role;
import pt.ua.juryflow.user.User;
import pt.ua.juryflow.user.UserRepository;

@ExtendWith(MockitoExtension.class)
class EnrolmentServiceTest {

    private final AuthenticatedUser admin = new AuthenticatedUser(1L, "admin", Role.PROFESSOR, true, 1L);
    private final AuthenticatedUser professor = new AuthenticatedUser(2L, "prof", Role.PROFESSOR, false, 2L);

    @Mock
    private EditionRepository editionRepository;
    @Mock
    private EditionEnrolmentRepository enrolmentRepository;
    @Mock
    private UserRepository userRepository;
    @InjectMocks
    private EnrolmentService service;

    private final Edition edition = new Edition(new Course("PRJ", "Project"), "2025/2026");

    private static User student(long id) {
        User user = User.student("s" + id, "h", "Student " + id, "s" + id + "@example.com", "N" + id);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    @Test
    void enrolsOnlyStudentsNotYetInTheEdition() {
        when(editionRepository.findById(5L)).thenReturn(Optional.of(edition));
        when(userRepository.findByIdIn(Set.of(10L, 11L))).thenReturn(List.of(student(10), student(11)));
        when(enrolmentRepository.findEnrolledStudentIds(5L, Set.of(10L, 11L))).thenReturn(Set.of(10L));

        var result = service.enrol(admin, 5L, new EnrolRequest(List.of(10L, 11L, 11L)));

        assertThat(result.enrolled()).containsExactly(11L);
        assertThat(result.alreadyEnrolled()).containsExactly(10L);
        verify(enrolmentRepository, times(1)).save(any(EditionEnrolment.class));
    }

    @Test
    void refusesProfessorsAndUnknownUsersBeforeSavingAnything() {
        User professorUser = User.professor("p", "h", "Prof", "p@example.com");
        ReflectionTestUtils.setField(professorUser, "id", 20L);
        when(editionRepository.findById(5L)).thenReturn(Optional.of(edition));
        when(userRepository.findByIdIn(Set.of(10L, 20L))).thenReturn(List.of(student(10), professorUser));

        assertThatThrownBy(() -> service.enrol(admin, 5L, new EnrolRequest(List.of(10L, 20L))))
                .isInstanceOf(BadRequestException.class);

        when(userRepository.findByIdIn(Set.of(10L, 30L))).thenReturn(List.of(student(10)));
        assertThatThrownBy(() -> service.enrol(admin, 5L, new EnrolRequest(List.of(10L, 30L))))
                .isInstanceOf(NotFoundException.class);

        verify(enrolmentRepository, never()).save(any());
    }

    @Test
    void removeFailsWhenNotEnrolled() {
        when(editionRepository.findById(5L)).thenReturn(Optional.of(edition));
        when(enrolmentRepository.deleteByEditionIdAndStudentId(5L, 10L)).thenReturn(0L);

        assertThatThrownBy(() -> service.remove(admin, 5L, 10L)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void unknownEditionIsNotFound() {
        when(editionRepository.findById(5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.listStudents(admin, 5L)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.enrol(admin, 5L, new EnrolRequest(List.of(1L)))).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.remove(admin, 5L, 1L)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void nonAdminsAreRefused() {
        assertThatThrownBy(() -> service.listStudents(professor, 5L)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.enrol(professor, 5L, new EnrolRequest(List.of(1L)))).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.remove(professor, 5L, 1L)).isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(editionRepository, enrolmentRepository, userRepository);
    }
}
