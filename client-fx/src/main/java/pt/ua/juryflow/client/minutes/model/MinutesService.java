package pt.ua.juryflow.client.minutes.model;

import pt.ua.juryflow.client.common.api.ApiClient;
import pt.ua.juryflow.client.common.api.DownloadedFile;

/** Minutes (JSON and PDF) and closing the project. Blocking calls: run them in a background task. */
public class MinutesService {

    private final ApiClient api;

    public MinutesService(ApiClient api) {
        this.api = api;
    }

    public MinutesResponse get(long projectId) {
        return api.get("/api/projects/" + projectId + "/minutes", MinutesResponse.class);
    }

    public DownloadedFile pdf(long projectId) {
        return api.download("/api/projects/" + projectId + "/minutes.pdf", "minutes-" + projectId + ".pdf");
    }

    /** Closes a GRADED project (jury or admin) and answers the official minutes. */
    public MinutesResponse close(long projectId) {
        return api.post("/api/projects/" + projectId + "/close", null, MinutesResponse.class);
    }
}
