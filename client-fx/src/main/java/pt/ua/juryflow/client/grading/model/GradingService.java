package pt.ua.juryflow.client.grading.model;

import pt.ua.juryflow.client.common.api.ApiClient;

/** Jury grading sheets and final grades. Blocking calls: run them in a background task. */
public class GradingService {

    private final ApiClient api;

    public GradingService(ApiClient api) {
        this.api = api;
    }
}
