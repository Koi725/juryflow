package pt.ua.juryflow.criterion.dto;

import java.math.BigDecimal;
import pt.ua.juryflow.criterion.Criterion;

public record CriterionResponse(
        Long id, Long editionId, String name, BigDecimal weight, BigDecimal scaleMin, BigDecimal scaleMax, int position) {

    public static CriterionResponse from(Criterion criterion) {
        return new CriterionResponse(
                criterion.getId(),
                criterion.getEdition().getId(),
                criterion.getName(),
                criterion.getWeight(),
                criterion.getScaleMin(),
                criterion.getScaleMax(),
                criterion.getPosition());
    }
}
