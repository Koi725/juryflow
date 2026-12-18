package pt.ua.juryflow.client.deliverable.model;

import pt.ua.juryflow.client.common.api.ApiClient;

/** Deliverable uploads, downloads and supervisor review. Blocking calls: run them in a background task. */
public class DeliverableService {

    private final ApiClient api;

    public DeliverableService(ApiClient api) {
        this.api = api;
    }
}
