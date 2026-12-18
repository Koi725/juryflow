package pt.ua.juryflow.client.common.model;

import pt.ua.juryflow.client.common.api.ApiClient;

/** Editions of the caller (GET /api/editions/mine). Blocking calls: run them in a background task. */
public class EditionService {

    private final ApiClient api;

    public EditionService(ApiClient api) {
        this.api = api;
    }
}
