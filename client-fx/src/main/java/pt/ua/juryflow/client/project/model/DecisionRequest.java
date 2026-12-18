package pt.ua.juryflow.client.project.model;

/** Approve needs supervisorId; reject and request changes need a comment of 5-1000 characters. */
public record DecisionRequest(
        DecisionKind decision, String comment, Long supervisorId) {
}
