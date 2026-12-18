package pt.ua.juryflow.client.admin.model;

import java.time.Instant;

public record LoginAuditResponse(
        Long id, Long userId, String username, boolean success, String failureReason, String address, Instant at) {
}
