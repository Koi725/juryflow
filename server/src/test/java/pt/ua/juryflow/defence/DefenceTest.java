package pt.ua.juryflow.defence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import pt.ua.juryflow.edition.Course;
import pt.ua.juryflow.edition.Edition;
import pt.ua.juryflow.project.Project;
import pt.ua.juryflow.user.User;

class DefenceTest {

    private static final Instant TEN = Instant.parse("2099-06-18T10:00:00Z");

    private final Edition edition = new Edition(new Course("PRJ", "Project"), "2025/2026");
    private final Project project = Project.propose(edition, student(1), "Theme", "Summary", List.of(student(1), student(2)));

    private static User student(long id) {
        User user = User.student("s" + id, "h", "Student " + id, "s@example.com", "N" + id);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    private static User professor(long id) {
        User user = User.professor("p" + id, "h", "Prof " + id, "p@example.com");
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    private Defence defence() {
        return new Defence(project, TEN, 45, " Room B2.04 ", professor(9), List.of(professor(1), professor(2), professor(3)));
    }

    @Test
    void theJuryIsExactlyThreeDistinctProfessors() {
        Defence defence = defence();

        assertThat(defence.getJury()).extracting(User::getId).containsExactly(1L, 2L, 3L);
        assertThat(defence.getRoom()).isEqualTo("Room B2.04");
        assertThat(defence.hasJuryMember(2L)).isTrue();
        assertThat(defence.hasJuryMember(9L)).isFalse();

        User one = professor(1);
        assertThatThrownBy(() -> new Defence(project, TEN, 45, "B2", professor(9), List.of(one, professor(2))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Defence(project, TEN, 45, "B2", professor(9), List.of(one, one, professor(2))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Defence(project, TEN, 45, "B2", professor(9),
                List.of(professor(1), professor(2), professor(3), professor(4))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Defence(project, TEN, 45, "B2", professor(9),
                List.of(professor(1), professor(2), student(3))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void durationAndRoomAreChecked() {
        List<User> jury = List.of(professor(1), professor(2), professor(3));
        assertThatThrownBy(() -> new Defence(project, TEN, 14, "B2", professor(9), jury)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Defence(project, TEN, 181, "B2", professor(9), jury)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Defence(project, TEN, 45, " ", professor(9), jury)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Defence(project, null, 45, "B2", professor(9), jury)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void slotsOverlapWhenTheyShareAnyMoment() {
        Defence defence = defence(); // 10:00 to 10:45

        assertThat(defence.endsAt()).isEqualTo(Instant.parse("2099-06-18T10:45:00Z"));
        assertThat(defence.overlaps(Instant.parse("2099-06-18T10:30:00Z"), Instant.parse("2099-06-18T11:15:00Z"))).isTrue();
        assertThat(defence.overlaps(Instant.parse("2099-06-18T09:30:00Z"), Instant.parse("2099-06-18T10:15:00Z"))).isTrue();
        assertThat(defence.overlaps(Instant.parse("2099-06-18T10:10:00Z"), Instant.parse("2099-06-18T10:20:00Z"))).isTrue();
        assertThat(defence.overlaps(Instant.parse("2099-06-18T09:00:00Z"), Instant.parse("2099-06-18T11:30:00Z"))).isTrue();
        // back to back is fine
        assertThat(defence.overlaps(Instant.parse("2099-06-18T10:45:00Z"), Instant.parse("2099-06-18T11:30:00Z"))).isFalse();
        assertThat(defence.overlaps(Instant.parse("2099-06-18T09:15:00Z"), Instant.parse("2099-06-18T10:00:00Z"))).isFalse();
    }

    @Test
    void reschedulingKeepsTheRulesAndReplacesTheJury() {
        Defence defence = defence();
        User p1 = professor(1);

        defence.reschedule(Instant.parse("2099-06-18T14:00:00Z"), 60, "B3", professor(9), List.of(p1, professor(2), professor(5)));

        assertThat(defence.getStartsAt()).isEqualTo(Instant.parse("2099-06-18T14:00:00Z"));
        assertThat(defence.getDurationMin()).isEqualTo(60);
        assertThat(defence.getJury()).extracting(User::getId).containsExactlyInAnyOrder(1L, 2L, 5L);
        assertThatThrownBy(() -> defence.reschedule(TEN, 60, "B3", professor(9), List.of(p1, p1, professor(2))))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
