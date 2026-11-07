package pt.ua.juryflow.grading;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * The grading formula, without any I/O.
 *
 * <pre>
 * member grade = outMin + (outMax - outMin) * sum(w_i * (score_i - min_i) / (max_i - min_i)) / sum(w_i)
 * final grade  = mean of the member grades across jury members
 * </pre>
 *
 * Each score is first normalised to its own criterion scale (0..1), so criteria on different scales can be mixed.
 * The result is expressed on the output scale (0..20 by default). With every criterion on the output scale this is
 * the plain weighted average of the scores.
 */
public final class GradeCalculator {

    private static final MathContext PRECISION = new MathContext(12, RoundingMode.HALF_UP);
    private static final int RESULT_DECIMALS = 2;

    private GradeCalculator() {
    }

    public record CriterionSpec(Long id, BigDecimal weight, BigDecimal scaleMin, BigDecimal scaleMax) {
    }

    public record Scale(BigDecimal min, BigDecimal max) {
    }

    /** The grade one jury member gives one student, or null while a criterion has no score. */
    public static BigDecimal memberGrade(List<CriterionSpec> criteria, Map<Long, BigDecimal> scores, Scale output) {
        if (criteria.isEmpty() || scores == null) {
            return null;
        }
        BigDecimal weighted = BigDecimal.ZERO;
        BigDecimal totalWeight = BigDecimal.ZERO;
        for (CriterionSpec criterion : criteria) {
            BigDecimal score = scores.get(criterion.id());
            if (score == null) {
                return null;
            }
            BigDecimal range = criterion.scaleMax().subtract(criterion.scaleMin());
            BigDecimal normalised = score.subtract(criterion.scaleMin()).divide(range, PRECISION);
            weighted = weighted.add(normalised.multiply(criterion.weight()));
            totalWeight = totalWeight.add(criterion.weight());
        }
        if (totalWeight.signum() == 0) {
            return null;
        }
        BigDecimal fraction = weighted.divide(totalWeight, PRECISION);
        return output.min().add(output.max().subtract(output.min()).multiply(fraction));
    }

    /** Mean of the available member grades (nulls are ignored); null when there is none. */
    public static BigDecimal finalGrade(Collection<BigDecimal> memberGrades) {
        List<BigDecimal> present = memberGrades.stream().filter(g -> g != null).toList();
        if (present.isEmpty()) {
            return null;
        }
        BigDecimal sum = present.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        return sum.divide(BigDecimal.valueOf(present.size()), PRECISION);
    }

    /** Grades are shown and stored with two decimals. */
    public static BigDecimal round(BigDecimal grade) {
        return grade == null ? null : grade.setScale(RESULT_DECIMALS, RoundingMode.HALF_UP);
    }
}
