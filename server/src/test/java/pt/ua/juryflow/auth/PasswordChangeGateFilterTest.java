package pt.ua.juryflow.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import pt.ua.juryflow.common.security.JsonErrorWriter;
import pt.ua.juryflow.user.Role;

class PasswordChangeGateFilterTest {

    private final JsonErrorWriter writer = mock(JsonErrorWriter.class);
    private final PasswordChangeGateFilter filter = new PasswordChangeGateFilter(writer);

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private static void authenticateAs(boolean mustChange) {
        AuthenticatedUser user = new AuthenticatedUser(1L, "ana", Role.STUDENT, false, 1L, mustChange);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user, null, List.of()));
    }

    private boolean passesThrough(String method, String path) throws Exception {
        MockFilterChain chain = new MockFilterChain();
        filter.doFilter(new MockHttpServletRequest(method, path), new MockHttpServletResponse(), chain);
        return chain.getRequest() != null;
    }

    @Test
    void onlyProfilePasswordChangeAndLogoutPassWhileAChangeIsPending() throws Exception {
        authenticateAs(true);

        assertThat(passesThrough("GET", "/api/me")).isTrue();
        assertThat(passesThrough("POST", "/api/me/password")).isTrue();
        assertThat(passesThrough("POST", "/api/auth/logout")).isTrue();

        assertThat(passesThrough("GET", "/api/projects/mine")).isFalse();
        assertThat(passesThrough("POST", "/api/projects")).isFalse();
        assertThat(passesThrough("GET", "/api/me/password")).isFalse();
        assertThat(passesThrough("PUT", "/api/me")).isFalse();
        verify(writer, org.mockito.Mockito.times(4))
                .write(any(), any(), eq(HttpStatus.FORBIDDEN), eq("PASSWORD_CHANGE_REQUIRED"), any());
    }

    @Test
    void everythingPassesOnceThePasswordWasChosenOrForAnonymousRequests() throws Exception {
        authenticateAs(false);
        assertThat(passesThrough("GET", "/api/projects/mine")).isTrue();

        SecurityContextHolder.clearContext();
        assertThat(passesThrough("POST", "/api/auth/login")).isTrue();
        verify(writer, never()).write(any(), any(), any(), any(), any());
    }
}
