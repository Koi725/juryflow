package pt.ua.juryflow.grading.dto;

import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.Map;

/** {@code studentId -> criterionId -> score}; a null score means "not filled in yet" (allowed when saving). */
public record ScoresRequest(@NotNull Map<Long, Map<Long, BigDecimal>> scores) {
}
