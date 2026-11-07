package pt.ua.juryflow.project.dto;

import java.time.Instant;
import java.util.List;
import pt.ua.juryflow.project.Project;
import pt.ua.juryflow.project.WorkflowState;
import pt.ua.juryflow.user.dto.PersonRef;

/** Same shape as the client's ProjectDetail. */
public record ProjectResponse(
        Long id,
        Long editionId,
        String theme,
        String summary,
        WorkflowState state,
        List<PersonRef> members,
        PersonRef supervisor,
        String reviewComment,
        Instant createdAt,
        Instant updatedAt) {

    public static ProjectResponse from(Project project) {
        return new ProjectResponse(
                project.getId(),
                project.getEdition().getId(),
                project.getTheme(),
                project.getSummary(),
                project.getState(),
                project.getStudents().stream().map(PersonRef::from).toList(),
                project.getSupervisor() == null ? null : PersonRef.from(project.getSupervisor()),
                project.getReviewComment(),
                project.getCreatedAt(),
                project.getUpdatedAt());
    }
}
