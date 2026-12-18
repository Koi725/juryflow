package pt.ua.juryflow.client.admin.model;

import pt.ua.juryflow.client.common.api.ApiClient;

/** Courses, editions and enrolment (admin). Blocking calls: run them in a background task. */
public class EditionAdminService {

    private final ApiClient api;

    public EditionAdminService(ApiClient api) {
        this.api = api;
    }
}
