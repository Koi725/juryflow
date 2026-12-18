package pt.ua.juryflow.client.common.model;

/** The project workflow states, in workflow order (docs/domain.md). */
public enum WorkflowState {
    PROPOSED,
    UNDER_EVALUATION,
    CHANGES_REQUESTED,
    REJECTED,
    APPROVED,
    SUPERVISOR_ASSIGNED,
    IN_PROGRESS,
    FINAL_SUBMITTED,
    DEFENCE_SCHEDULED,
    DEFENDED,
    GRADED,
    CLOSED
}
