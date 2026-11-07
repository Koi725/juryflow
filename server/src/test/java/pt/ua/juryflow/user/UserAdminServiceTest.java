package pt.ua.juryflow.user;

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
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import pt.ua.juryflow.auth.AuthenticatedUser;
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

    @Test
    void listRejectsBadPaging() {
        assertThatThrownBy(() -> service.list(admin, null, null, null, -1, 20)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.list(admin, null, null, null, 0, 0)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.list(admin, null, null, null, 0, UserAdminService.MAX_PAGE_SIZE + 1))
                .isInstanceOf(BadRequestException.class);
    }
}
