package pt.ua.juryflow.client.admin.model;

import pt.ua.juryflow.client.common.api.ApiClient;

/** Milestones of an edition (admin). Blocking calls: run them in a background task. */
public class MilestoneService {

    private final ApiClient api;

    public MilestoneService(ApiClient api) {
        this.api = api;
    }
}
