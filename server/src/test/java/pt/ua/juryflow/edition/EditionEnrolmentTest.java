package pt.ua.juryflow.edition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import pt.ua.juryflow.user.User;

class EditionEnrolmentTest {

    private final Edition edition = new Edition(new Course("PRJ", "Project"), "2025/2026");

    @Test
    void enrolsAStudent() {
        User student = User.student("ana", "h", "Ana", "ana@example.com", "100001");

        EditionEnrolment enrolment = new EditionEnrolment(edition, student);

        assertThat(enrolment.getStudent()).isSameAs(student);
        assertThat(enrolment.getEdition()).isSameAs(edition);
    }

    @Test
    void refusesProfessorsAndNulls() {
        User professor = User.professor("p", "h", "Prof", "p@example.com");

        assertThatThrownBy(() -> new EditionEnrolment(edition, professor)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new EditionEnrolment(edition, null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new EditionEnrolment(null, professor)).isInstanceOf(IllegalArgumentException.class);
    }
}
