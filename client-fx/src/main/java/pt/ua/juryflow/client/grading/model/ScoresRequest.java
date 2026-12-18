package pt.ua.juryflow.client.grading.model;

import java.math.BigDecimal;
import java.util.Map;

/** studentId to criterionId to score (null for an empty cell while saving). */
public record ScoresRequest(
        Map<Long, Map<Long, BigDecimal>> scores) {
}
