package pt.ua.juryflow.client.project.model;

import java.time.Instant;
import pt.ua.juryflow.client.common.model.PersonRef;
import pt.ua.juryflow.client.common.model.WorkflowState;

public record ProjectEventResponse(
        Long id, Long projectId, Instant at, PersonRef actor, String action, WorkflowState fromState,
        WorkflowState toState, String comment) {
}
