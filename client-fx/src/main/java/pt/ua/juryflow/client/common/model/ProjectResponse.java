package pt.ua.juryflow.client.common.model;

import java.time.Instant;
import java.util.List;

public record ProjectResponse(
        Long id, Long editionId, String theme, String summary, WorkflowState state, List<PersonRef> members,
        PersonRef supervisor, String reviewComment, Instant createdAt, Instant updatedAt) {
}
