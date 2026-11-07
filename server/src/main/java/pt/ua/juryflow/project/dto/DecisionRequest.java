package pt.ua.juryflow.project.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Approve needs a supervisor; reject and request-changes need a comment of 5 to 1000 characters. */
public record DecisionRequest(
        @NotNull ProposalDecisionKind decision,
        @Size(max = 1000) String comment,
        Long supervisorId) {
}
