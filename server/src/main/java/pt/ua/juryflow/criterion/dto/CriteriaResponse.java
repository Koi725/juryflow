package pt.ua.juryflow.criterion.dto;

import java.math.BigDecimal;
import java.util.List;
import pt.ua.juryflow.criterion.CriterionService;

/**
 * The criteria of an edition, whether their weights already add up to 100 (grading needs that) and whether they are
 * locked because a jury sheet was already submitted.
 */
public record CriteriaResponse(List<CriterionResponse> criteria, BigDecimal totalWeight, boolean complete, boolean locked) {

    public static CriteriaResponse of(List<CriterionResponse> criteria, BigDecimal totalWeight, boolean locked) {
        return new CriteriaResponse(
                criteria, totalWeight, totalWeight.compareTo(CriterionService.FULL_WEIGHT) == 0, locked);
    }
}
