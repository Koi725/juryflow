package pt.ua.juryflow.client.defence.model;

import pt.ua.juryflow.client.common.api.ApiClient;

/** Defence scheduling and the session record. Blocking calls: run them in a background task. */
public class DefenceService {

    private final ApiClient api;

    public DefenceService(ApiClient api) {
        this.api = api;
    }
}
