package pt.ua.juryflow.client.admin.model;

import com.fasterxml.jackson.core.type.TypeReference;
import pt.ua.juryflow.client.common.api.ApiClient;
import pt.ua.juryflow.client.common.api.Query;
import pt.ua.juryflow.client.common.model.PageResponse;

/** Login activity (admin). Blocking calls: run them in a background task. */
public class AuditService {

    private final ApiClient api;

    public AuditService(ApiClient api) {
        this.api = api;
    }

    /** Login attempts, newest first. */
    public PageResponse<LoginAuditResponse> logins(int page, int size) {
        String path = Query.path("/api/admin/audit/logins").param("page", page).param("size", size).build();
        return api.get(path, new TypeReference<PageResponse<LoginAuditResponse>>() { });
    }
}
