package pt.ua.juryflow.client.auth.model;

import pt.ua.juryflow.client.common.api.ApiClient;

/** Login, logout, current user, password change. Blocking calls: run them in a background task. */
public class AuthService {

    private final ApiClient api;

    public AuthService(ApiClient api) {
        this.api = api;
    }
}
