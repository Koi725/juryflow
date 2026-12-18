package pt.ua.juryflow.client.deliverable.model;

import java.nio.file.Path;
import java.util.List;
import pt.ua.juryflow.client.common.api.ApiClient;
import pt.ua.juryflow.client.common.api.DownloadedFile;
import pt.ua.juryflow.client.common.api.Multipart;

/** Deliverable uploads, downloads and supervisor review. Blocking calls: run them in a background task. */
public class DeliverableService {

    private final ApiClient api;

    public DeliverableService(ApiClient api) {
        this.api = api;
    }

    /** One row per milestone of the project's edition. */
    public List<DeliverableRowResponse> list(long projectId) {
        return api.getList("/api/projects/" + projectId + "/deliverables", DeliverableRowResponse.class);
    }

    /** Uploads a file; replaces the previous one as a new version. */
    public SubmissionResponse upload(long projectId, long milestoneId, Path file, String notes) {
        Multipart body = new Multipart()
                .file("file", file, Multipart.contentTypeOf(file))
                .text("milestoneId", String.valueOf(milestoneId))
                .text("notes", notes == null || notes.isBlank() ? null : notes);
        return api.postMultipart("/api/projects/" + projectId + "/deliverables", body, SubmissionResponse.class);
    }

    /** Any version id works. */
    public DownloadedFile download(long submissionId) {
        return api.download("/api/deliverables/" + submissionId + "/download", "deliverable-" + submissionId);
    }

    public List<ReviewItemResponse> awaitingReview() {
        return api.getList("/api/deliverables/awaiting-review", ReviewItemResponse.class);
    }

    public ReviewItemResponse review(long submissionId) {
        return api.get("/api/deliverables/" + submissionId + "/review", ReviewItemResponse.class);
    }

    public SubmissionResponse acknowledge(long submissionId) {
        return api.post("/api/deliverables/" + submissionId + "/acknowledge", null, SubmissionResponse.class);
    }

    public SubmissionResponse comment(long submissionId, String text) {
        return api.post("/api/deliverables/" + submissionId + "/comments", new CommentRequest(text), SubmissionResponse.class);
    }
}
