package pt.ua.juryflow.client.deliverable.model;

import java.time.Instant;
import java.util.List;
import pt.ua.juryflow.client.common.model.PersonRef;

/** {@code id} is the current file version; it changes when the file is replaced. */
public record SubmissionResponse(
        Long id, Long projectId, Long milestoneId, int version, Instant submittedAt, PersonRef submittedBy,
        String fileName, long fileSizeKb, long sizeBytes, String contentType, String sha256, String notes,
        SubmissionStatus status, boolean late, List<CommentResponse> comments) {
}
