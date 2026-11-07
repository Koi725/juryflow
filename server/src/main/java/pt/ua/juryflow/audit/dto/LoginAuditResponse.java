package pt.ua.juryflow.audit.dto;

import java.time.Instant;
import pt.ua.juryflow.audit.AuthEvent;

/** One login attempt. {@code userId} is null when the username does not exist; {@code failureReason} only on failures. */
public record LoginAuditResponse(
        Long id, Long userId, String username, boolean success, String failureReason, String address, Instant at) {

    public static LoginAuditResponse from(AuthEvent event) {
        return new LoginAuditResponse(
                event.getId(), event.getUserId(), event.getUsername(), event.isSuccess(), event.getFailureReason(),
                event.getAddress(), event.getCreatedAt());
    }
}
