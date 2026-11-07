package pt.ua.juryflow.milestone.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

/** {@code position} is optional on create (appended after the last milestone) and on update (kept as is). */
public record MilestoneRequest(
        @NotBlank @Size(max = 200) String name,
        @Size(max = 2000) String description,
        @NotNull Instant deadline,
        @Min(1) Integer position) {
}
