package pt.ua.juryflow.client.admin.model;

import java.time.Instant;
import pt.ua.juryflow.client.common.model.MilestoneType;

public record MilestoneRequest(
        String name, String description, Instant deadline, Integer position, MilestoneType type) {
}
