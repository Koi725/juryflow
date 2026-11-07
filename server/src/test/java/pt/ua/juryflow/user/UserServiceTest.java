package pt.ua.juryflow.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import pt.ua.juryflow.auth.AuthTokenRepository;
import pt.ua.juryflow.auth.AuthenticatedUser;
import pt.ua.juryflow.common.error.BadRequestException;
import pt.ua.juryflow.common.error.NotFoundException;
import pt.ua.juryflow.user.dto.ChangePasswordRequest;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    private final AuthenticatedUser caller = new AuthenticatedUser(7L, "ana", Role.STUDENT, false, 70L);

    @Mock
    private UserRepository userRepository;
    @Mock
    private AuthTokenRepository authTokenRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @InjectMocks
    private UserService service;

    private User user() {
        User user = User.student("ana", "old-hash", "Ana", "ana@example.com", "100001");
        ReflectionTestUtils.setField(user, "id", 7L);
        return user;
    }

    @Test
    void changesPasswordAndSignsOutOtherSessions() {
        User user = user();
        when(userRepository.findById(7L)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("current-pw", "old-hash")).thenReturn(true);
        when(passwordEncoder.encode("brand-new-pw")).thenReturn("new-hash");

        service.changePassword(caller, new ChangePasswordRequest("current-pw", "brand-new-pw"));

        assertThat(user.getPasswordHash()).isEqualTo("new-hash");
        verify(authTokenRepository).revokeAllExcept(7L, 70L);
    }

    @Test
    void wrongCurrentPasswordChangesNothing() {
        User user = user();
        when(userRepository.findById(7L)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("nope", "old-hash")).thenReturn(false);

        assertThatThrownBy(() -> service.changePassword(caller, new ChangePasswordRequest("nope", "brand-new-pw")))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Current password is incorrect");

        assertThat(user.getPasswordHash()).isEqualTo("old-hash");
        verify(authTokenRepository, never()).revokeAllExcept(7L, 70L);
    }

    @Test
    void newPasswordMustDiffer() {
        when(userRepository.findById(7L)).thenReturn(Optional.of(user()));
        when(passwordEncoder.matches("same-password", "old-hash")).thenReturn(true);

        assertThatThrownBy(() -> service.changePassword(caller, new ChangePasswordRequest("same-password", "same-password")))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void unknownCallerIsNotFound() {
        when(userRepository.findById(7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.changePassword(caller, new ChangePasswordRequest("a", "bbbbbbbb")))
                .isInstanceOf(NotFoundException.class);
    }
}
