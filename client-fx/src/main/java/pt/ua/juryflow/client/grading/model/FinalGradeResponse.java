package pt.ua.juryflow.client.grading.model;

import java.math.BigDecimal;
import java.util.List;
import pt.ua.juryflow.client.common.model.PersonRef;

public record FinalGradeResponse(
        PersonRef student, List<BigDecimal> memberGrades, BigDecimal finalGrade) {
}
