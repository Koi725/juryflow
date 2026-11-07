package pt.ua.juryflow.project.dto;

import java.time.Instant;
import pt.ua.juryflow.project.ProjectEvent;
import pt.ua.juryflow.project.WorkflowState;
import pt.ua.juryflow.user.dto.PersonRef;

public record ProjectEventResponse(
        Long id,
        Long projectId,
        Instant at,
        PersonRef actor,
        String action,
        WorkflowState fromState,
        WorkflowState toState,
        String comment) {

    public static ProjectEventResponse from(ProjectEvent event) {
        return new ProjectEventResponse(
                event.getId(),
                event.getProject().getId(),
                event.getCreatedAt(),
                PersonRef.from(event.getActor()),
                event.getAction(),
                event.getFromState(),
                event.getToState(),
                event.getComment());
    }
}
