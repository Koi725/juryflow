package pt.ua.juryflow.client.minutes.model;

import java.math.BigDecimal;
import java.util.List;
import pt.ua.juryflow.client.common.model.PersonRef;

public record CriterionSummaryResponse(
        Long criterionId, String name, BigDecimal weight, BigDecimal scaleMin, BigDecimal scaleMax,
        List<StudentAverage> averages) {

    public record StudentAverage(PersonRef student, BigDecimal average) {
    }
}
