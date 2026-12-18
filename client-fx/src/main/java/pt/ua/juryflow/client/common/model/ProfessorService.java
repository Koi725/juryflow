package pt.ua.juryflow.client.common.model;

import java.util.List;
import pt.ua.juryflow.client.common.api.ApiClient;

/** Active professors, to pick supervisors and jury members. Blocking calls: run them in a background task. */
public class ProfessorService {

    private final ApiClient api;

    public ProfessorService(ApiClient api) {
        this.api = api;
    }

    public List<UserResponse> listActive() {
        return api.getList("/api/professors", UserResponse.class);
    }
}
