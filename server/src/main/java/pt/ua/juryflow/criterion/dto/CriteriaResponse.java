package pt.ua.juryflow.criterion.dto;

import java.math.BigDecimal;
import java.util.List;
import pt.ua.juryflow.criterion.CriterionService;

/** The criteria of an edition plus whether their weights already add up to 100 (grading needs that). */
public record CriteriaResponse(List<CriterionResponse> criteria, BigDecimal totalWeight, boolean complete) {

    public static CriteriaResponse of(List<CriterionResponse> criteria, BigDecimal totalWeight) {
        return new CriteriaResponse(criteria, totalWeight, totalWeight.compareTo(CriterionService.FULL_WEIGHT) == 0);
    }
}
