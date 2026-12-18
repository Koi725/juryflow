package pt.ua.juryflow.client.common.model;

import java.util.List;
import pt.ua.juryflow.client.common.api.ApiClient;

/** Editions of the caller (GET /api/editions/mine). Blocking calls: run them in a background task. */
public class EditionService {

    private final ApiClient api;

    public EditionService(ApiClient api) {
        this.api = api;
    }

    /** A student's enrolled editions; every edition for a professor. */
    public List<EditionResponse> mine() {
        return api.getList("/api/editions/mine", EditionResponse.class);
    }
}
