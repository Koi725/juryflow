package pt.ua.juryflow.deliverable.dto;

import java.time.Instant;
import java.util.List;
import pt.ua.juryflow.user.dto.PersonRef;

/**
 * Same fields as the client's Submission, plus version, exact size, content type and checksum.
 * {@code id} is the id of the current file version: it changes when the deliverable is replaced.
 */
public record SubmissionResponse(
        Long id,
        Long projectId,
        Long milestoneId,
        int version,
        Instant submittedAt,
        PersonRef submittedBy,
        String fileName,
        long fileSizeKb,
        long sizeBytes,
        String contentType,
        String sha256,
        String notes,
        SubmissionStatus status,
        boolean late,
        List<CommentResponse> comments) {
}
