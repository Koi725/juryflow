package pt.ua.juryflow.grading.dto;

import java.math.BigDecimal;
import java.util.List;
import pt.ua.juryflow.user.dto.PersonRef;

/** Same shape as the client's FinalGrade. Member grades follow the jury order; null while a sheet is incomplete. */
public record FinalGradeResponse(PersonRef student, List<BigDecimal> memberGrades, BigDecimal finalGrade) {
}
