package pt.ua.juryflow.edition;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import pt.ua.juryflow.PostgresIntegrationTest;
import pt.ua.juryflow.user.User;
import pt.ua.juryflow.user.UserRepository;

/** Verifies that the Flyway schema itself enforces uniqueness and check constraints. */
class SchemaConstraintsIT extends PostgresIntegrationTest {

    @Autowired
    private CourseRepository courseRepository;
    @Autowired
    private EditionRepository editionRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void sameCourseAndAcademicYearCannotBeDuplicated() {
        Course course = courseRepository.save(new Course("DUP-1", "Duplicate test"));
        editionRepository.saveAndFlush(new Edition(course, "2025/2026"));

        assertThatThrownBy(() -> editionRepository.saveAndFlush(new Edition(course, "2025/2026")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void sameCourseInAnotherYearIsAllowed() {
        Course course = courseRepository.save(new Course("OK-1", "Two years"));
        editionRepository.saveAndFlush(new Edition(course, "2025/2026"));

        editionRepository.saveAndFlush(new Edition(course, "2026/2027"));
    }

    @Test
    void usernameMustBeUnique() {
        userRepository.saveAndFlush(User.student("dup-user", "h", "One", "one@example.com", "sc-n1"));

        assertThatThrownBy(() ->
                userRepository.saveAndFlush(User.student("dup-user", "h", "Two", "two@example.com", "sc-n2")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void databaseRejectsAdminStudent() {
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO users (username, password_hash, full_name, email, role, is_admin) "
                        + "VALUES ('bad-admin', 'h', 'Bad', 'b@example.com', 'STUDENT', TRUE)"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void databaseRejectsUnknownRole() {
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO users (username, password_hash, full_name, email, role) "
                        + "VALUES ('bad-role', 'h', 'Bad', 'b@example.com', 'DEAN')"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void studentNumberMustBeUnique() {
        userRepository.saveAndFlush(User.student("sn-user-1", "h", "One", "one@example.com", "dup-number"));

        assertThatThrownBy(() -> userRepository.saveAndFlush(
                User.student("sn-user-2", "h", "Two", "two@example.com", "dup-number")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void databaseRejectsStudentWithoutStudentNumber() {
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO users (username, password_hash, full_name, email, role) "
                        + "VALUES ('no-number', 'h', 'No Number', 'n@example.com', 'STUDENT')"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void professorDoesNotNeedAStudentNumber() {
        jdbc.update("INSERT INTO users (username, password_hash, full_name, email, role) "
                + "VALUES ('prof-no-number', 'h', 'Prof', 'p@example.com', 'PROFESSOR')");
    }

    @Test
    void criterionWeightAndScaleAreChecked() {
        Course course = courseRepository.save(new Course("CK-1", "Check test"));
        Edition edition = editionRepository.saveAndFlush(new Edition(course, "2025/2026"));

        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO criteria (edition_id, name, weight, scale_min, scale_max, position) "
                        + "VALUES (?, 'bad weight', 101, 0, 20, 1)", edition.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO criteria (edition_id, name, weight, scale_min, scale_max, position) "
                        + "VALUES (?, 'bad scale', 50, 20, 20, 1)", edition.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void enrolmentIsUniquePerEditionAndStudent() {
        Course course = courseRepository.save(new Course("EN-1", "Enrolment test"));
        Edition edition = editionRepository.saveAndFlush(new Edition(course, "2025/2026"));
        User student = userRepository.saveAndFlush(User.student("en-user", "h", "En", "en@example.com", "en-1"));
        jdbc.update("INSERT INTO edition_students (edition_id, student_id) VALUES (?, ?)", edition.getId(), student.getId());

        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO edition_students (edition_id, student_id) VALUES (?, ?)", edition.getId(), student.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
