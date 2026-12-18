package pt.ua.juryflow.client.admin.model;

import java.math.BigDecimal;

public record CriterionResponse(
        Long id, Long editionId, String name, BigDecimal weight, BigDecimal scaleMin, BigDecimal scaleMax, int position) {
}
