package pt.ua.juryflow.client.grading.model;

import java.math.BigDecimal;

public record GradingCriterionResponse(
        Long id, Long editionId, String name, BigDecimal weight, BigDecimal scaleMin, BigDecimal scaleMax) {
}
