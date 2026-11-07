package pt.ua.juryflow.grading;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import pt.ua.juryflow.grading.GradeCalculator.CriterionSpec;
import pt.ua.juryflow.grading.GradeCalculator.Scale;

class GradeCalculatorTest {

    private static final Scale TWENTY = new Scale(BigDecimal.ZERO, new BigDecimal("20"));

    private static BigDecimal d(String value) {
        return new BigDecimal(value);
    }

    private static CriterionSpec criterion(long id, String weight, String min, String max) {
        return new CriterionSpec(id, d(weight), d(min), d(max));
    }

    private static final List<CriterionSpec> FOUR = List.of(
            criterion(1, "30", "0", "20"), criterion(2, "30", "0", "20"),
            criterion(3, "20", "0", "20"), criterion(4, "20", "0", "20"));

    private static Map<Long, BigDecimal> scores(String... values) {
        Map<Long, BigDecimal> map = new HashMap<>();
        for (int i = 0; i < values.length; i++) {
            map.put((long) i + 1, values[i] == null ? null : d(values[i]));
        }
        return map;
    }

    @Test
    void onTheOutputScaleItIsThePlainWeightedAverage() {
        // (16*30 + 15*30 + 14*20 + 15*20) / 100 = 15.1
        BigDecimal grade = GradeCalculator.memberGrade(FOUR, scores("16", "15", "14", "15"), TWENTY);

        assertThat(GradeCalculator.round(grade)).isEqualByComparingTo("15.10");
    }

    @Test
    void weightsMatter() {
        BigDecimal grade = GradeCalculator.memberGrade(FOUR, scores("20", "10", "0", "0"), TWENTY);

        assertThat(GradeCalculator.round(grade)).isEqualByComparingTo("9.00");
    }

    @Test
    void scoresAreNormalisedToEachCriterionsOwnScale() {
        // 5 on 0..10 is half; 15 on 0..30 is half; 3 on 1..5 is half -> everything at the middle of a 0..20 scale
        List<CriterionSpec> mixed = List.of(
                criterion(1, "40", "0", "10"), criterion(2, "40", "0", "30"), criterion(3, "20", "1", "5"));

        BigDecimal grade = GradeCalculator.memberGrade(mixed, scores("5", "15", "3"), TWENTY);

        assertThat(GradeCalculator.round(grade)).isEqualByComparingTo("10.00");
    }

    @Test
    void aMaximumScoreOnEveryScaleGivesTheTopOfTheOutputScaleAndAMinimumTheBottom() {
        List<CriterionSpec> mixed = List.of(criterion(1, "50", "0", "10"), criterion(2, "50", "1", "5"));

        assertThat(GradeCalculator.round(GradeCalculator.memberGrade(mixed, scores("10", "5"), TWENTY))).isEqualByComparingTo("20.00");
        assertThat(GradeCalculator.round(GradeCalculator.memberGrade(mixed, scores("0", "1"), TWENTY))).isEqualByComparingTo("0.00");
    }

    @Test
    void theOutputScaleCanBeChanged() {
        BigDecimal grade = GradeCalculator.memberGrade(FOUR, scores("10", "10", "10", "10"), new Scale(d("0"), d("10")));

        assertThat(GradeCalculator.round(grade)).isEqualByComparingTo("5.00");
    }

    @Test
    void aMissingScoreMeansNoGradeYet() {
        assertThat(GradeCalculator.memberGrade(FOUR, scores("16", null, "14", "15"), TWENTY)).isNull();
        assertThat(GradeCalculator.memberGrade(FOUR, scores("16", "15"), TWENTY)).isNull();
        assertThat(GradeCalculator.memberGrade(FOUR, null, TWENTY)).isNull();
        assertThat(GradeCalculator.memberGrade(List.of(), scores(), TWENTY)).isNull();
    }

    @Test
    void theFinalGradeIsTheMeanOfTheMemberGrades() {
        BigDecimal fin = GradeCalculator.finalGrade(List.of(d("16"), d("12"), d("14")));

        assertThat(GradeCalculator.round(fin)).isEqualByComparingTo("14.00");
    }

    @Test
    void membersWithoutAGradeAreLeftOutOfTheMean() {
        java.util.List<BigDecimal> grades = new java.util.ArrayList<>(List.of(d("16"), d("12")));
        grades.add(null);

        assertThat(GradeCalculator.round(GradeCalculator.finalGrade(grades))).isEqualByComparingTo("14.00");
        assertThat(GradeCalculator.finalGrade(new java.util.ArrayList<>(java.util.Collections.singletonList((BigDecimal) null)))).isNull();
        assertThat(GradeCalculator.finalGrade(List.of())).isNull();
    }

    @Test
    void studentsOfOneGroupGetTheirOwnGrades() {
        // three jury members, two students of the same group, different scores
        List<Map<Long, BigDecimal>> forAna = List.of(
                scores("16", "16", "16", "16"), scores("12", "12", "12", "12"), scores("14", "14", "14", "14"));
        List<Map<Long, BigDecimal>> forBruno = List.of(
                scores("10", "10", "10", "10"), scores("20", "20", "20", "20"), scores("15", "15", "15", "15"));

        BigDecimal ana = finalOf(forAna);
        BigDecimal bruno = finalOf(forBruno);

        assertThat(ana).isEqualByComparingTo("14.00");
        assertThat(bruno).isEqualByComparingTo("15.00");
        assertThat(ana).isNotEqualByComparingTo(bruno);
    }

    @Test
    void resultsAreRoundedHalfUpToTwoDecimals() {
        assertThat(GradeCalculator.round(d("14.005"))).isEqualByComparingTo("14.01");
        assertThat(GradeCalculator.round(d("14.004"))).isEqualByComparingTo("14.00");
        assertThat(GradeCalculator.round(null)).isNull();
    }

    @Test
    void thirdsDoNotLoseAccuracy() {
        // (10 + 10 + 11) / 3 = 10.3333...
        assertThat(GradeCalculator.round(GradeCalculator.finalGrade(List.of(d("10"), d("10"), d("11")))))
                .isEqualByComparingTo("10.33");
    }

    private static BigDecimal finalOf(List<Map<Long, BigDecimal>> perMember) {
        List<BigDecimal> memberGrades = perMember.stream()
                .map(scores -> GradeCalculator.memberGrade(FOUR, scores, TWENTY)).toList();
        return GradeCalculator.round(GradeCalculator.finalGrade(memberGrades));
    }
}
