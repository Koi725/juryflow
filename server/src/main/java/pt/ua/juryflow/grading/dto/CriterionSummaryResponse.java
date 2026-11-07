package pt.ua.juryflow.grading.dto;

import java.math.BigDecimal;
import java.util.List;
import pt.ua.juryflow.user.dto.PersonRef;

/** Average raw score per student for one criterion, over the jury members who submitted. */
public record CriterionSummaryResponse(
        Long criterionId, String name, BigDecimal weight, BigDecimal scaleMin, BigDecimal scaleMax,
        List<StudentAverage> averages) {

    public record StudentAverage(PersonRef student, BigDecimal average) {
    }
}
