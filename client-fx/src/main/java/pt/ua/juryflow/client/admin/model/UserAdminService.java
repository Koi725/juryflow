package pt.ua.juryflow.client.admin.model;

import pt.ua.juryflow.client.common.api.ApiClient;
import pt.ua.juryflow.client.common.api.Query;
import com.fasterxml.jackson.core.type.TypeReference;
import pt.ua.juryflow.client.common.model.PageResponse;
import pt.ua.juryflow.client.common.model.Role;
import pt.ua.juryflow.client.common.model.UserResponse;

/** Students, professors and admin rights (admin). Blocking calls: run them in a background task. */
public class UserAdminService {

    private final ApiClient api;

    public UserAdminService(ApiClient api) {
        this.api = api;
    }

    public UserResponse createStudent(RegisterStudentRequest request) {
        return api.post("/api/users/students", request, UserResponse.class);
    }

    public UserResponse createProfessor(RegisterProfessorRequest request) {
        return api.post("/api/users/professors", request, UserResponse.class);
    }

    /** 409 LAST_ADMIN when it would remove the last active administrator. */
    public UserResponse setAdmin(long userId, boolean admin) {
        return api.put("/api/users/" + userId + "/admin", new SetAdminRequest(admin), UserResponse.class);
    }

    /** Null filters are left out of the query. */
    public PageResponse<UserResponse> list(Role role, Boolean active, String q, int page, int size) {
        String path = Query.path("/api/users")
                .param("role", role)
                .param("active", active)
                .param("q", q == null ? null : q.trim())
                .param("page", page)
                .param("size", size)
                .build();
        return api.get(path, new TypeReference<PageResponse<UserResponse>>() { });
    }

    public UserResponse get(long userId) {
        return api.get("/api/users/" + userId, UserResponse.class);
    }

    public UserResponse deactivate(long userId) {
        return api.post("/api/users/" + userId + "/deactivate", null, UserResponse.class);
    }

    public UserResponse reactivate(long userId) {
        return api.post("/api/users/" + userId + "/reactivate", null, UserResponse.class);
    }
}
