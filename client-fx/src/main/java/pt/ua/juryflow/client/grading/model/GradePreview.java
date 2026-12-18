package pt.ua.juryflow.client.grading.model;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The live grade of one student from the caller's cells, with the server's formula (docs/domain.md):
 * every score is normalised to its criterion scale, weighted, and expressed on the output scale.
 * Rounded half-up to two decimals.
 */
public final class GradePreview {

    private static final MathContext PRECISION = new MathContext(30, RoundingMode.HALF_UP);

    private GradePreview() {
    }

    /**
     * @param cells criterionId to score for one student (null or missing: not entered)
     * @return the grade on the output scale, or null while a criterion has no score, a score is outside
     *         its scale, or the weights add up to zero
     */
    public static BigDecimal grade(List<GradingCriterionResponse> criteria, GradingSheetResponse.Scale scale,
                                   Map<Long, BigDecimal> cells) {
        if (criteria == null || criteria.isEmpty() || scale == null) {
            return null;
        }
        BigDecimal weighted = BigDecimal.ZERO;
        BigDecimal weights = BigDecimal.ZERO;
        for (GradingCriterionResponse criterion : criteria) {
            BigDecimal score = cells == null ? null : cells.get(criterion.id());
            if (score == null || cellError(criterion, score) != null) {
                return null;
            }
            BigDecimal span = criterion.scaleMax().subtract(criterion.scaleMin());
            BigDecimal normalised = score.subtract(criterion.scaleMin()).divide(span, PRECISION);
            weighted = weighted.add(normalised.multiply(criterion.weight(), PRECISION), PRECISION);
            weights = weights.add(criterion.weight());
        }
        if (weights.signum() <= 0) {
            return null;
        }
        BigDecimal outSpan = scale.max().subtract(scale.min());
        BigDecimal grade = scale.min().add(outSpan.multiply(weighted.divide(weights, PRECISION), PRECISION), PRECISION);
        return grade.setScale(2, RoundingMode.HALF_UP);
    }

    /** The message for a score outside the criterion's scale; null when the cell is empty or fine. */
    public static String cellError(GradingCriterionResponse criterion, BigDecimal score) {
        if (score == null) {
            return null;
        }
        if (score.compareTo(criterion.scaleMin()) < 0 || score.compareTo(criterion.scaleMax()) > 0) {
            return "Between " + criterion.scaleMin().stripTrailingZeros().toPlainString() + " and "
                    + criterion.scaleMax().stripTrailingZeros().toPlainString();
        }
        if (score.scale() > 2 && score.stripTrailingZeros().scale() > 2) {
            return "At most two decimals";
        }
        return null;
    }

    /**
     * Checks a whole sheet (studentId to criterionId to score). The key of an error is
     * {@code studentId-criterionId}, as the server names it. With {@code requireAll} an empty cell is an error too.
     */
    public static Map<String, String> validate(List<GradingCriterionResponse> criteria, List<Long> studentIds,
                                               Map<Long, Map<Long, BigDecimal>> scores, boolean requireAll) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (Long studentId : studentIds) {
            Map<Long, BigDecimal> row = scores == null ? Map.of() : scores.getOrDefault(studentId, Map.of());
            for (GradingCriterionResponse criterion : criteria) {
                BigDecimal score = row.get(criterion.id());
                String key = studentId + "-" + criterion.id();
                if (score == null) {
                    if (requireAll) {
                        errors.put(key, "Enter a score");
                    }
                } else {
                    String message = cellError(criterion, score);
                    if (message != null) {
                        errors.put(key, message);
                    }
                }
            }
        }
        return errors;
    }
}
