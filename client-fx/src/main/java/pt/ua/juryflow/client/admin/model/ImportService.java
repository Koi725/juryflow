package pt.ua.juryflow.client.admin.model;

import pt.ua.juryflow.client.common.api.ApiClient;

/** Excel import of students with dry run (admin). Blocking calls: run them in a background task. */
public class ImportService {

    private final ApiClient api;

    public ImportService(ApiClient api) {
        this.api = api;
    }
}
