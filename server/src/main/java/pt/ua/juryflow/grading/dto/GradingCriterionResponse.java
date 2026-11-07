package pt.ua.juryflow.grading.dto;

import java.math.BigDecimal;
import pt.ua.juryflow.criterion.Criterion;

public record GradingCriterionResponse(
        Long id, Long editionId, String name, BigDecimal weight, BigDecimal scaleMin, BigDecimal scaleMax) {

    public static GradingCriterionResponse from(Criterion criterion) {
        return new GradingCriterionResponse(
                criterion.getId(), criterion.getEdition().getId(), criterion.getName(), criterion.getWeight(),
                criterion.getScaleMin(), criterion.getScaleMax());
    }
}
