package pt.ua.juryflow.client.auth.model;

import pt.ua.juryflow.client.common.api.ApiClient;
import pt.ua.juryflow.client.common.api.ApiException;
import pt.ua.juryflow.client.common.model.UserResponse;

/** Login, logout, current user, password change. Blocking calls: run them in a background task. */
public class AuthService {

    private final ApiClient api;

    public AuthService(ApiClient api) {
        this.api = api;
    }

    /** Signs in and keeps the token in the ApiClient (memory only). */
    public LoginResponse login(String username, String password) {
        LoginResponse response = api.postAnonymous("/api/auth/login", new LoginRequest(username, password), LoginResponse.class);
        api.setToken(response.token());
        return response;
    }

    /** Revokes the token on the server; the local token is dropped even when the server cannot be reached. */
    public void logout() {
        try {
            if (api.hasToken()) {
                api.post("/api/auth/logout", null, Void.class);
            }
        } catch (ApiException ignored) {
            // Signing out locally is what matters.
        } finally {
            api.setToken(null);
        }
    }

    public UserResponse me() {
        return api.get("/api/me", UserResponse.class);
    }

    /** Changes the password, then reads the user again (mustChangePassword is now false). */
    public UserResponse changePassword(String currentPassword, String newPassword) {
        api.post("/api/me/password", new ChangePasswordRequest(currentPassword, newPassword), Void.class);
        return me();
    }
}
