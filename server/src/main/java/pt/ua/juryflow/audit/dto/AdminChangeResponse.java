package pt.ua.juryflow.audit.dto;

import java.time.Instant;
import pt.ua.juryflow.audit.AdminChange;
import pt.ua.juryflow.audit.AdminChangeKind;

/** One admin change: who, what, on which target, when, and a short before/after summary. */
public record AdminChangeResponse(
        Long id, Long actorId, String actorUsername, AdminChangeKind kind, String targetType, Long targetId,
        String targetLabel, String summary, Instant at) {

    public static AdminChangeResponse from(AdminChange change) {
        return new AdminChangeResponse(
                change.getId(), change.getActorId(), change.getActorUsername(), change.getKind(),
                change.getTargetType(), change.getTargetId(), change.getTargetLabel(), change.getSummary(),
                change.getOccurredAt());
    }
}
