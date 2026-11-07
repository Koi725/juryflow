package pt.ua.juryflow.project.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/** A new proposal. The author is added to {@code memberIds} when missing. */
public record CreateProposalRequest(
        @NotNull Long editionId,
        @NotNull @Size(min = 5, max = 120) String theme,
        @NotNull @Size(min = 30, max = 1500) String summary,
        @NotEmpty @Size(max = 5) List<@NotNull Long> memberIds) {
}
