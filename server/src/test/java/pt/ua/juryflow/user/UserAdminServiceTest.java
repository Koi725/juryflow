package pt.ua.juryflow.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import pt.ua.juryflow.audit.AdminChangeKind;
import pt.ua.juryflow.audit.AdminChangeRecorder;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.user.dto.RegisterProfessorRequest;
import pt.ua.juryflow.common.error.BadRequestException;
import pt.ua.juryflow.common.error.ConflictException;
import pt.ua.juryflow.common.error.ForbiddenException;
import pt.ua.juryflow.common.error.NotFoundException;
import pt.ua.juryflow.user.dto.RegisterStudentRequest;

@ExtendWith(MockitoExtension.class)
class UserAdminServiceTest {

    private final AuthenticatedUser admin = new AuthenticatedUser(1L, "admin", Role.PROFESSOR, true, 1L);
    private final AuthenticatedUser professor = new AuthenticatedUser(2L, "prof", Role.PROFESSOR, false, 2L);
    private final AuthenticatedUser student = new AuthenticatedUser(3L, "stu", Role.STUDENT, false, 3L);

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private AdminChangeRecorder recorder;
    @InjectMocks
    private UserAdminService service;

    private final RegisterStudentRequest request =
            new RegisterStudentRequest(" ana ", "secret-pw-1", "Ana Silva", "ana@example.com", " 100001 ");

    @Test
    void registersAStudentWithEncodedPasswordAndTrimmedKeys() {
        when(passwordEncoder.encode("secret-pw-1")).thenReturn("encoded");
        when(userRepository.save(any(User.class))).thenAnswer(call -> call.getArgument(0));

        service.registerStudent(admin, request);

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertThat(saved.getValue().getUsername()).isEqualTo("ana");
        assertThat(saved.getValue().getStudentNumber()).isEqualTo("100001");
        assertThat(saved.getValue().getPasswordHash()).isEqualTo("encoded");
        assertThat(saved.getValue().getRole()).isEqualTo(Role.STUDENT);
        assertThat(saved.getValue().isAdmin()).isFalse();
    }

    @Test
    void rejectsTakenUsernameAndStudentNumber() {
        when(userRepository.existsByUsername("ana")).thenReturn(true);
        assertThatThrownBy(() -> service.registerStudent(admin, request)).isInstanceOf(ConflictException.class);

        when(userRepository.existsByUsername("ana")).thenReturn(false);
        when(userRepository.existsByStudentNumber("100001")).thenReturn(true);
        assertThatThrownBy(() -> service.registerStudent(admin, request)).isInstanceOf(ConflictException.class);

        verify(userRepository, never()).save(any());
    }

    @Test
    void everyOperationRequiresAnAdministrator() {
        for (AuthenticatedUser caller : new AuthenticatedUser[] {professor, student}) {
            assertThatThrownBy(() -> service.registerStudent(caller, request)).isInstanceOf(ForbiddenException.class);
            assertThatThrownBy(() -> service.list(caller, null, null, null, 0, 20)).isInstanceOf(ForbiddenException.class);
            assertThatThrownBy(() -> service.get(caller, 9L)).isInstanceOf(ForbiddenException.class);
            assertThatThrownBy(() -> service.deactivate(caller, 9L)).isInstanceOf(ForbiddenException.class);
            assertThatThrownBy(() -> service.reactivate(caller, 9L)).isInstanceOf(ForbiddenException.class);
        }
        verifyNoInteractions(userRepository, passwordEncoder);
    }

    @Test
    void deactivateAndReactivateToggleTheActiveFlag() {
        User user = User.student("ana", "h", "Ana", "ana@example.com", "100001");
        when(userRepository.findById(9L)).thenReturn(Optional.of(user));

        assertThat(service.deactivate(admin, 9L).active()).isFalse();
        assertThat(service.reactivate(admin, 9L).active()).isTrue();
    }

    @Test
    void adminCannotDeactivateTheirOwnAccount() {
        assertThatThrownBy(() -> service.deactivate(admin, admin.userId())).isInstanceOf(BadRequestException.class);
        verifyNoInteractions(userRepository);
    }

    @Test
    void unknownUserIsNotFound() {
        when(userRepository.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(admin, 9L)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.deactivate(admin, 9L)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.reactivate(admin, 9L)).isInstanceOf(NotFoundException.class);
    }

    private User storedUser(User user, long id) {
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    private String recordedSummary(AdminChangeKind kind, Long targetId) {
        ArgumentCaptor<String> summary = ArgumentCaptor.forClass(String.class);
        verify(recorder).record(eq(admin), eq(kind), eq("USER"), eq(targetId), any(), summary.capture());
        verifyNoMoreInteractions(recorder);
        return summary.getValue();
    }

    @Test
    void creatingAStudentRecordsOneEntryWithoutSecrets() {
        when(passwordEncoder.encode("secret-pw-1")).thenReturn("encoded-hash");
        when(userRepository.save(any(User.class))).thenAnswer(call -> storedUser(call.getArgument(0), 7L));

        service.registerStudent(admin, request);

        String summary = recordedSummary(AdminChangeKind.USER_CREATED, 7L);
        assertThat(summary).contains("100001").doesNotContain("secret-pw-1").doesNotContain("encoded-hash");
    }

    @Test
    void creatingAProfessorRecordsOneEntry() {
        when(passwordEncoder.encode("secret-pw-2")).thenReturn("encoded-hash");
        when(userRepository.save(any(User.class))).thenAnswer(call -> storedUser(call.getArgument(0), 8L));

        service.createProfessor(admin,
                new RegisterProfessorRequest("prof2", "secret-pw-2", "Prof Two", "p2@example.com", true));

        String summary = recordedSummary(AdminChangeKind.USER_CREATED, 8L);
        assertThat(summary).contains("administrator").doesNotContain("secret-pw-2").doesNotContain("encoded-hash");
    }

    @Test
    void failedCreationRecordsNothing() {
        when(userRepository.existsByUsername("ana")).thenReturn(true);

        assertThatThrownBy(() -> service.registerStudent(admin, request)).isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> service.registerStudent(professor, request)).isInstanceOf(ForbiddenException.class);

        verifyNoInteractions(recorder);
    }

    @Test
    void deactivateAndReactivateEachRecordOneEntry() {
        User user = storedUser(User.student("ana", "h", "Ana", "ana@example.com", "100001"), 9L);
        when(userRepository.findById(9L)).thenReturn(Optional.of(user));

        service.deactivate(admin, 9L);
        verify(recorder).record(eq(admin), eq(AdminChangeKind.USER_DEACTIVATED), eq("USER"), eq(9L), eq("ana"), any());
        service.reactivate(admin, 9L);
        verify(recorder).record(eq(admin), eq(AdminChangeKind.USER_REACTIVATED), eq("USER"), eq(9L), eq("ana"), any());
        verifyNoMoreInteractions(recorder);
    }

    @Test
    void failedDeactivateAndReactivateRecordNothing() {
        when(userRepository.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.deactivate(admin, 9L)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.reactivate(admin, 9L)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.deactivate(admin, admin.userId())).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.deactivate(professor, 9L)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.reactivate(student, 9L)).isInstanceOf(ForbiddenException.class);

        verifyNoInteractions(recorder);
    }

    @Test
    void grantingAndRevokingAdminEachRecordOneEntry() {
        User user = storedUser(User.professor("prof", "h", "Prof", "p@example.com"), 9L);
        when(userRepository.findById(9L)).thenReturn(Optional.of(user));
        when(userRepository.countByAdminTrueAndActiveTrue()).thenReturn(2L);

        service.setAdmin(admin, 9L, true);
        verify(recorder).record(eq(admin), eq(AdminChangeKind.ADMIN_GRANTED), eq("USER"), eq(9L), eq("prof"), any());
        service.setAdmin(admin, 9L, false);
        verify(recorder).record(eq(admin), eq(AdminChangeKind.ADMIN_REVOKED), eq("USER"), eq(9L), eq("prof"), any());
        verifyNoMoreInteractions(recorder);
    }

    @Test
    void failedAdminChangesRecordNothing() {
        User onlyAdmin = storedUser(User.adminProfessor("boss", "h", "Boss", "b@example.com"), 9L);
        User studentUser = storedUser(User.student("ana", "h", "Ana", "ana@example.com", "100001"), 10L);
        when(userRepository.findById(9L)).thenReturn(Optional.of(onlyAdmin));
        when(userRepository.findById(10L)).thenReturn(Optional.of(studentUser));
        when(userRepository.countByAdminTrueAndActiveTrue()).thenReturn(1L);
        when(userRepository.findById(admin.userId())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.setAdmin(admin, 9L, false)).isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> service.setAdmin(admin, 10L, true)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.setAdmin(admin, admin.userId(), false)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.setAdmin(professor, 9L, true)).isInstanceOf(ForbiddenException.class);

        verifyNoInteractions(recorder);
    }

    @Test
    void passwordResetRecordsOneEntryNeverThePassword() {
        User user = storedUser(User.student("ana", "old-hash", "Ana", "ana@example.com", "100001"), 9L);
        when(userRepository.findById(9L)).thenReturn(Optional.of(user));
        when(passwordEncoder.encode("Brand-new-pw-9")).thenReturn("new-hash-value");

        service.resetPassword(admin, 9L, "Brand-new-pw-9");

        String summary = recordedSummary(AdminChangeKind.PASSWORD_RESET, 9L);
        assertThat(summary).doesNotContain("Brand-new-pw-9").doesNotContain("new-hash-value")
                .doesNotContain("old-hash");
        assertThat(user.getPasswordHash()).isEqualTo("new-hash-value");
        assertThat(user.isMustChangePassword()).isTrue();
    }

    @Test
    void failedPasswordResetRecordsNothing() {
        when(userRepository.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.resetPassword(admin, 9L, "Brand-new-pw-9")).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.resetPassword(professor, 9L, "Brand-new-pw-9")).isInstanceOf(ForbiddenException.class);

        verifyNoInteractions(recorder);
    }

    @Test
    void listRejectsBadPaging() {
        assertThatThrownBy(() -> service.list(admin, null, null, null, -1, 20)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.list(admin, null, null, null, 0, 0)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.list(admin, null, null, null, 0, UserAdminService.MAX_PAGE_SIZE + 1))
                .isInstanceOf(BadRequestException.class);
    }
}
