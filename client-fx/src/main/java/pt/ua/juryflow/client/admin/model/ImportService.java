package pt.ua.juryflow.client.admin.model;

import java.nio.file.Path;
import pt.ua.juryflow.client.common.api.ApiClient;
import pt.ua.juryflow.client.common.api.Multipart;
import pt.ua.juryflow.client.common.api.Query;

/** Excel import of students with dry run (admin). Blocking calls: run them in a background task. */
public class ImportService {

    private final ApiClient api;

    public ImportService(ApiClient api) {
        this.api = api;
    }

    /** Uploads the .xlsx as multipart {@code file}; with {@code dryRun} nothing is written. */
    public ImportReport importStudents(long editionId, Path xlsx, boolean dryRun) {
        String path = Query.path("/api/editions/" + editionId + "/students/import").param("dryRun", dryRun).build();
        Multipart body = new Multipart().file("file", xlsx, Multipart.contentTypeOf(xlsx));
        return api.postMultipart(path, body, ImportReport.class);
    }
}
