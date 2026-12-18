package pt.ua.juryflow.client.common.model;

import pt.ua.juryflow.client.common.api.ApiClient;
import pt.ua.juryflow.client.common.api.ApiException;

/** GET /api/health (no token). Blocking calls: run them in a background task. */
public class HealthService {

    private final ApiClient api;

    public HealthService(ApiClient api) {
        this.api = api;
    }

    /** The health answer; a 503 (database down) still answers a body with status DOWN. */
    public HealthResponse check() {
        try {
            return api.get("/api/health", HealthResponse.class);
        } catch (ApiException e) {
            if (e.status() == 503) {
                return new HealthResponse("DOWN", "DOWN", null);
            }
            throw e;
        }
    }
}
