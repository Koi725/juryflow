package pt.ua.juryflow.client.grading.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class GradePreviewTest {

    private static final GradingSheetResponse.Scale OUT = new GradingSheetResponse.Scale(BigDecimal.ZERO, new BigDecimal("20"));

    private static GradingCriterionResponse criterion(long id, String weight, String min, String max) {
        return new GradingCriterionResponse(id, 1L, "c" + id, new BigDecimal(weight), new BigDecimal(min), new BigDecimal(max));
    }

    private static Map<Long, BigDecimal> cells(String... scores) {
        Map<Long, BigDecimal> map = new HashMap<>();
        for (int i = 0; i < scores.length; i++) {
            map.put((long) (i + 1), scores[i] == null ? null : new BigDecimal(scores[i]));
        }
        return map;
    }

    @Test
    void weightedAverageWhenEveryCriterionIsOnTheOutputScale() {
        List<GradingCriterionResponse> criteria = List.of(criterion(1, "60", "0", "20"), criterion(2, "40", "0", "20"));
        assertThat(GradePreview.grade(criteria, OUT, cells("15", "10"))).isEqualByComparingTo("13.00");
    }

    @Test
    void normalisesDifferentCriterionScales() {
        // 0-10 scale: 8 -> 0.8; 0-100 scale: 50 -> 0.5; weights 50/50 -> 0.65 * 20 = 13
        List<GradingCriterionResponse> criteria = List.of(criterion(1, "50", "0", "10"), criterion(2, "50", "0", "100"));
        assertThat(GradePreview.grade(criteria, OUT, cells("8", "50"))).isEqualByComparingTo("13.00");
    }

    @Test
    void honoursANonZeroScaleMinimum() {
        // 1-5 scale: 4 -> 0.75; 0-20: 10 -> 0.5; weights 25/75 -> 0.5625 * 20 = 11.25
        List<GradingCriterionResponse> criteria = List.of(criterion(1, "25", "1", "5"), criterion(2, "75", "0", "20"));
        assertThat(GradePreview.grade(criteria, OUT, cells("4", "10"))).isEqualByComparingTo("11.25");
    }

    @Test
    void usesTheOutputScaleOfTheSheet() {
        List<GradingCriterionResponse> criteria = List.of(criterion(1, "100", "0", "10"));
        GradingSheetResponse.Scale hundred = new GradingSheetResponse.Scale(BigDecimal.ZERO, new BigDecimal("100"));
        assertThat(GradePreview.grade(criteria, hundred, cells("7.5"))).isEqualByComparingTo("75.00");
    }

    @Test
    void roundsHalfUpToTwoDecimals() {
        // 1/3 of 20 = 6.666.. -> 6.67; an exact half goes up
        List<GradingCriterionResponse> third = List.of(criterion(1, "100", "0", "3"));
        assertThat(GradePreview.grade(third, OUT, cells("1"))).isEqualByComparingTo("6.67");
        List<GradingCriterionResponse> half = List.of(criterion(1, "100", "0", "8"));
        assertThat(GradePreview.grade(half, OUT, cells("1.01"))).isEqualByComparingTo("2.53"); // 2.525 exactly
    }

    @Test
    void isNullWhileIncompleteOrInvalid() {
        List<GradingCriterionResponse> criteria = List.of(criterion(1, "60", "0", "20"), criterion(2, "40", "0", "10"));
        assertThat(GradePreview.grade(criteria, OUT, cells("15", null))).isNull();
        assertThat(GradePreview.grade(criteria, OUT, cells("15"))).isNull();
        assertThat(GradePreview.grade(criteria, OUT, cells("15", "11"))).isNull();
        assertThat(GradePreview.grade(criteria, OUT, null)).isNull();
        assertThat(GradePreview.grade(List.of(), OUT, cells())).isNull();
    }

    @Test
    void bounds() {
        List<GradingCriterionResponse> criteria = List.of(criterion(1, "100", "0", "10"));
        assertThat(GradePreview.grade(criteria, OUT, cells("0"))).isEqualByComparingTo("0.00");
        assertThat(GradePreview.grade(criteria, OUT, cells("10"))).isEqualByComparingTo("20.00");
    }

    @Test
    void validatesCellsAgainstEachScale() {
        GradingCriterionResponse small = criterion(1, "50", "0", "10");
        GradingCriterionResponse big = criterion(2, "50", "1", "100");
        assertThat(GradePreview.cellError(small, new BigDecimal("10"))).isNull();
        assertThat(GradePreview.cellError(small, new BigDecimal("10.01"))).isEqualTo("Between 0 and 10");
        assertThat(GradePreview.cellError(big, new BigDecimal("0.5"))).isEqualTo("Between 1 and 100");
        assertThat(GradePreview.cellError(big, new BigDecimal("55.555"))).isEqualTo("At most two decimals");
        assertThat(GradePreview.cellError(big, null)).isNull();
    }

    @Test
    void validatesAWholeSheet() {
        List<GradingCriterionResponse> criteria = List.of(criterion(1, "50", "0", "10"), criterion(2, "50", "0", "20"));
        Map<Long, Map<Long, BigDecimal>> scores = Map.of(
                7L, Map.of(1L, new BigDecimal("11"), 2L, new BigDecimal("5")),
                8L, Map.of(1L, new BigDecimal("3")));
        assertThat(GradePreview.validate(criteria, List.of(7L, 8L), scores, false)).containsOnlyKeys("7-1");
        assertThat(GradePreview.validate(criteria, List.of(7L, 8L), scores, true)).containsOnlyKeys("7-1", "8-2");
    }
}
