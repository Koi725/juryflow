package pt.ua.juryflow.client.admin.model;

import pt.ua.juryflow.client.common.api.ApiClient;

/** Grading criteria of an edition (admin). Blocking calls: run them in a background task. */
public class CriteriaService {

    private final ApiClient api;

    public CriteriaService(ApiClient api) {
        this.api = api;
    }
}
