package pt.ua.juryflow.client.common.model;

import pt.ua.juryflow.client.common.api.ApiClient;

/** GET /api/health (no token). Blocking calls: run them in a background task. */
public class HealthService {

    private final ApiClient api;

    public HealthService(ApiClient api) {
        this.api = api;
    }
}
