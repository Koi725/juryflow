package pt.ua.juryflow.criterion.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/** The complete criteria set of an edition. Weights must add up to exactly 100. */
public record CriteriaReplaceRequest(@NotEmpty @Size(max = 50) List<@NotNull @Valid CriterionRequest> criteria) {
}
