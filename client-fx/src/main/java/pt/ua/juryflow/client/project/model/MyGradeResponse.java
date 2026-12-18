package pt.ua.juryflow.client.project.model;

import java.math.BigDecimal;
import java.time.Instant;

public record MyGradeResponse(
        Long studentId, BigDecimal finalGrade, int scale, Instant closedAt) {
}
