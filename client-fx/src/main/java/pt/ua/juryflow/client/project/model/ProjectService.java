package pt.ua.juryflow.client.project.model;

import pt.ua.juryflow.client.common.api.ApiClient;

/** Proposals, project reads, evaluation, decisions, supervisor change, own grade. Blocking calls: run them in a background task. */
public class ProjectService {

    private final ApiClient api;

    public ProjectService(ApiClient api) {
        this.api = api;
    }
}
