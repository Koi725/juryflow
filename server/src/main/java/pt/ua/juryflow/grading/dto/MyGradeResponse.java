package pt.ua.juryflow.grading.dto;

import java.math.BigDecimal;
import java.time.Instant;

/** A student's own final grade. Nothing about other students or about individual jury members. */
public record MyGradeResponse(Long studentId, BigDecimal finalGrade, int scale, Instant closedAt) {
}
