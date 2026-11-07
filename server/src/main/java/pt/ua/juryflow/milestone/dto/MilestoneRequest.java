package pt.ua.juryflow.milestone.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import pt.ua.juryflow.milestone.MilestoneType;

/**
 * {@code position} is optional on create (appended after the last milestone) and on update (kept as is).
 * {@code type} defaults to INTERMEDIATE; an edition has at most one FINAL milestone.
 */
public record MilestoneRequest(
        @NotBlank @Size(max = 200) String name,
        @Size(max = 2000) String description,
        @NotNull Instant deadline,
        @Min(1) Integer position,
        MilestoneType type) {
}
