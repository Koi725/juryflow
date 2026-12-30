package pt.ua.juryflow.edition;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import pt.ua.juryflow.audit.AdminChangeKind;
import pt.ua.juryflow.audit.AdminChangeRecorder;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.common.error.BadRequestException;
import pt.ua.juryflow.common.error.ForbiddenException;
import pt.ua.juryflow.common.error.NotFoundException;
import pt.ua.juryflow.edition.dto.EnrolRequest;
import pt.ua.juryflow.user.Role;
import pt.ua.juryflow.user.User;
import pt.ua.juryflow.user.UserRepository;

/** Admin change records written by {@link EnrolmentService}. */
@ExtendWith(MockitoExtension.class)
class EnrolmentRecordingTest {

    private final AuthenticatedUser admin = new AuthenticatedUser(1L, "admin", Role.PROFESSOR, true, 1L);
    private final AuthenticatedUser professor = new AuthenticatedUser(2L, "prof", Role.PROFESSOR, false, 2L);

    @Mock
    private EditionRepository editionRepository;
    @Mock
    private EditionEnrolmentRepository enrolmentRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private AdminChangeRecorder recorder;

    private EnrolmentService service;
    private final Edition edition = new Edition(new Course("PRJ", "Project"), "2025/2026");

    @BeforeEach
    void setUp() {
        service = new EnrolmentService(editionRepository, enrolmentRepository, userRepository, recorder);
        ReflectionTestUtils.setField(edition, "id", 5L);
    }

    private static User student(long id) {
        User user = User.student("s" + id, "h", "Student " + id, "s" + id + "@example.com", "N" + id);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    @Test
    void enrolRecordsOneEntry() {
        when(editionRepository.findById(5L)).thenReturn(Optional.of(edition));
        when(userRepository.findByIdIn(Set.of(10L, 11L))).thenReturn(List.of(student(10), student(11)));
        when(enrolmentRepository.findEnrolledStudentIds(5L, Set.of(10L, 11L))).thenReturn(Set.of(10L));

        service.enrol(admin, 5L, new EnrolRequest(List.of(10L, 11L)));

        verify(recorder).record(eq(admin), eq(AdminChangeKind.ENROLMENT_CHANGED), eq("EDITION"), eq(5L),
                eq("PRJ 2025/2026"), eq("Enrolled 1 student(s), 1 already enrolled"));
        verifyNoMoreInteractions(recorder);
    }

    @Test
    void enrolOfOnlyAlreadyEnrolledStudentsChangesNothingAndRecordsNothing() {
        when(editionRepository.findById(5L)).thenReturn(Optional.of(edition));
        when(userRepository.findByIdIn(Set.of(10L))).thenReturn(List.of(student(10)));
        when(enrolmentRepository.findEnrolledStudentIds(5L, Set.of(10L))).thenReturn(Set.of(10L));

        service.enrol(admin, 5L, new EnrolRequest(List.of(10L)));

        verifyNoInteractions(recorder);
    }

    @Test
    void unenrolRecordsOneEntry() {
        when(editionRepository.findById(5L)).thenReturn(Optional.of(edition));
        when(enrolmentRepository.deleteByEditionIdAndStudentId(5L, 10L)).thenReturn(1L);

        service.remove(admin, 5L, 10L);

        verify(recorder).record(eq(admin), eq(AdminChangeKind.ENROLMENT_CHANGED), eq("EDITION"), eq(5L),
                eq("PRJ 2025/2026"), any());
        verifyNoMoreInteractions(recorder);
    }

    @Test
    void failedEnrolmentChangesRecordNothing() {
        User professorUser = User.professor("p", "h", "Prof", "p@example.com");
        ReflectionTestUtils.setField(professorUser, "id", 20L);
        when(editionRepository.findById(5L)).thenReturn(Optional.of(edition));
        when(userRepository.findByIdIn(Set.of(10L, 20L))).thenReturn(List.of(student(10), professorUser));
        when(userRepository.findByIdIn(Set.of(30L))).thenReturn(List.of());
        when(enrolmentRepository.deleteByEditionIdAndStudentId(5L, 10L)).thenReturn(0L);

        assertThatThrownBy(() -> service.enrol(admin, 5L, new EnrolRequest(List.of(10L, 20L))))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.enrol(admin, 5L, new EnrolRequest(List.of(30L))))
                .isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.remove(admin, 5L, 10L)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.enrol(professor, 5L, new EnrolRequest(List.of(10L))))
                .isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.remove(professor, 5L, 10L)).isInstanceOf(ForbiddenException.class);

        verifyNoInteractions(recorder);
    }
}
