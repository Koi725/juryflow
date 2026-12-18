package pt.ua.juryflow.client.common.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class MilestoneTypeTest {

    @Test
    void labelsAreReadable() {
        assertThat(MilestoneType.INTERMEDIATE.label()).isEqualTo("Intermediate");
        assertThat(MilestoneType.FINAL.label()).isEqualTo("Final");
    }

    @Test
    void everyTypeHasALabelThatIsNotTheConstantName() {
        for (MilestoneType type : MilestoneType.values()) {
            assertThat(type.label()).isNotBlank().isNotEqualTo(type.name());
        }
    }
}
