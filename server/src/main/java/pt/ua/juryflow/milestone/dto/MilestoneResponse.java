package pt.ua.juryflow.milestone.dto;

import java.time.Instant;
import pt.ua.juryflow.milestone.MilestoneType;
import pt.ua.juryflow.milestone.Milestone;

public record MilestoneResponse(
        Long id, Long editionId, String name, String description, Instant deadline, int position, MilestoneType type) {

    public static MilestoneResponse from(Milestone milestone) {
        return new MilestoneResponse(
                milestone.getId(),
                milestone.getEdition().getId(),
                milestone.getName(),
                milestone.getDescription(),
                milestone.getDeadline(),
                milestone.getPosition(),
                milestone.getType());
    }
}
