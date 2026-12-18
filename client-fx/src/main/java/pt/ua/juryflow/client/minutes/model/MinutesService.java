package pt.ua.juryflow.client.minutes.model;

import pt.ua.juryflow.client.common.api.ApiClient;

/** Minutes (JSON and PDF) and closing the project. Blocking calls: run them in a background task. */
public class MinutesService {

    private final ApiClient api;

    public MinutesService(ApiClient api) {
        this.api = api;
    }
}
