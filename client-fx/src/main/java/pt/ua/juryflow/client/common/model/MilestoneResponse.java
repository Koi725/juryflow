package pt.ua.juryflow.client.common.model;

import java.time.Instant;

public record MilestoneResponse(
        Long id, Long editionId, String name, String description, Instant deadline, int position,
        MilestoneType type) {
}
