package pt.ua.juryflow.client.admin.model;

import pt.ua.juryflow.client.common.api.ApiClient;

/** Login activity (admin). Blocking calls: run them in a background task. */
public class AuditService {

    private final ApiClient api;

    public AuditService(ApiClient api) {
        this.api = api;
    }
}
