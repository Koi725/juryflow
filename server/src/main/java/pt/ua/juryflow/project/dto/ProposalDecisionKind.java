package pt.ua.juryflow.project.dto;

import pt.ua.juryflow.project.WorkflowState;

public enum ProposalDecisionKind {
    APPROVE(WorkflowState.APPROVED),
    REJECT(WorkflowState.REJECTED),
    REQUEST_CHANGES(WorkflowState.CHANGES_REQUESTED);

    private final WorkflowState target;

    ProposalDecisionKind(WorkflowState target) {
        this.target = target;
    }

    public WorkflowState target() {
        return target;
    }
}
