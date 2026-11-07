package pt.ua.juryflow.criterion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import pt.ua.juryflow.edition.Course;
import pt.ua.juryflow.edition.Edition;

class CriterionTest {

    private final Edition edition = new Edition(new Course("PRJ", "Project"), "2025/2026");

    private static BigDecimal d(String value) {
        return new BigDecimal(value);
    }

    @Test
    void createsAValidCriterion() {
        Criterion criterion = new Criterion(edition, " Content ", d("40"), d("0"), d("20"), 1);

        assertThat(criterion.getName()).isEqualTo("Content");
        assertThat(criterion.getWeight()).isEqualByComparingTo("40");
        assertThat(criterion.getScaleMax()).isEqualByComparingTo("20");
    }

    @Test
    void weightMustBeBetweenZeroExclusiveAndOneHundred() {
        assertThat(new Criterion(edition, "A", d("100"), d("0"), d("20"), 1).getWeight()).isEqualByComparingTo("100");
        assertThat(new Criterion(edition, "A", d("0.01"), d("0"), d("20"), 1).getWeight()).isEqualByComparingTo("0.01");
        assertThatThrownBy(() -> new Criterion(edition, "A", d("0"), d("0"), d("20"), 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Criterion(edition, "A", d("-1"), d("0"), d("20"), 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Criterion(edition, "A", d("100.01"), d("0"), d("20"), 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Criterion(edition, "A", null, d("0"), d("20"), 1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void scaleMinMustBeLowerThanScaleMax() {
        assertThatThrownBy(() -> new Criterion(edition, "A", d("10"), d("20"), d("20"), 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Criterion(edition, "A", d("10"), d("20"), d("0"), 1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsBlankNameBadPositionAndMissingEdition() {
        assertThatThrownBy(() -> new Criterion(edition, " ", d("10"), d("0"), d("20"), 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Criterion(edition, "A", d("10"), d("0"), d("20"), 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Criterion(null, "A", d("10"), d("0"), d("20"), 1)).isInstanceOf(IllegalArgumentException.class);
    }
}
