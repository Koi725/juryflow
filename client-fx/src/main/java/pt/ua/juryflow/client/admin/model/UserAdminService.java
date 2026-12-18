package pt.ua.juryflow.client.admin.model;

import pt.ua.juryflow.client.common.api.ApiClient;

/** Students, professors and admin rights (admin). Blocking calls: run them in a background task. */
public class UserAdminService {

    private final ApiClient api;

    public UserAdminService(ApiClient api) {
        this.api = api;
    }
}
