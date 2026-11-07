package pt.ua.juryflow.milestone;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import pt.ua.juryflow.edition.Course;
import pt.ua.juryflow.edition.Edition;

class MilestoneTest {

    private final Edition edition = new Edition(new Course("PRJ", "Project"), "2025/2026");
    private final Instant deadline = Instant.parse("2026-03-01T23:59:00Z");

    @Test
    void trimsTextAndDefaultsDescriptionToEmpty() {
        Milestone milestone = new Milestone(edition, " Proposal ", null, deadline, 1, MilestoneType.INTERMEDIATE);

        assertThat(milestone.getName()).isEqualTo("Proposal");
        assertThat(milestone.getDescription()).isEmpty();
        assertThat(milestone.getDeadline()).isEqualTo(deadline);
    }

    @Test
    void rejectsInvalidValues() {
        assertThatThrownBy(() -> new Milestone(edition, " ", "d", deadline, 1, MilestoneType.INTERMEDIATE)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Milestone(edition, "n", "d", null, 1, MilestoneType.INTERMEDIATE)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Milestone(edition, "n", "d", deadline, 0, MilestoneType.INTERMEDIATE)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Milestone(null, "n", "d", deadline, 1, MilestoneType.INTERMEDIATE)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void updateReplacesAllEditableFields() {
        Milestone milestone = new Milestone(edition, "Proposal", "d", deadline, 1, MilestoneType.INTERMEDIATE);

        milestone.update("Design", "new", deadline.plusSeconds(60), 3, MilestoneType.FINAL);

        assertThat(milestone.getName()).isEqualTo("Design");
        assertThat(milestone.getPosition()).isEqualTo(3);
        assertThat(milestone.getDeadline()).isEqualTo(deadline.plusSeconds(60));
    }
}
