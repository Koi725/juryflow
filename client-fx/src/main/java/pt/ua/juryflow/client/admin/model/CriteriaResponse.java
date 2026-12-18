package pt.ua.juryflow.client.admin.model;

import java.math.BigDecimal;
import java.util.List;

/** {@code locked}: a jury sheet of the edition was submitted, so the criteria are read-only. */
public record CriteriaResponse(
        List<CriterionResponse> criteria, BigDecimal totalWeight, boolean complete, boolean locked) {
}
