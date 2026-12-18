package pt.ua.juryflow.client.admin.model;

import java.math.BigDecimal;

public record CriterionRequest(
        String name, BigDecimal weight, BigDecimal scaleMin, BigDecimal scaleMax, Integer position) {
}
