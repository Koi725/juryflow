package pt.ua.juryflow.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class UserTest {

    @Test
    void adminIsAFlagOnAProfessor() {
        User admin = User.adminProfessor("root", "h", "Root", "root@example.com");

        assertThat(admin.getRole()).isEqualTo(Role.PROFESSOR);
        assertThat(admin.isAdmin()).isTrue();
    }

    @Test
    void studentsAreNeverAdmin() {
        assertThat(User.student("ana", "h", "Ana", "ana@example.com", "100001").isAdmin()).isFalse();
    }

    @Test
    void newUsersAreActiveAndCanBeDeactivated() {
        User user = User.professor("p", "h", "Prof", "p@example.com");
        assertThat(user.isActive()).isTrue();

        user.deactivate();

        assertThat(user.isActive()).isFalse();
    }

    @Test
    void rejectsBlankFields() {
        assertThatThrownBy(() -> User.student(" ", "h", "Ana", "ana@example.com", "100001"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void studentsMustHaveAStudentNumber() {
        assertThatThrownBy(() -> User.student("ana", "h", "Ana", "ana@example.com", " "))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> User.student("ana", "h", "Ana", "ana@example.com", null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void studentNumberIsTrimmedAndProfessorsHaveNone() {
        assertThat(User.student("ana", "h", "Ana", "ana@example.com", " 100001 ").getStudentNumber())
                .isEqualTo("100001");
        assertThat(User.professor("p", "h", "Prof", "p@example.com").getStudentNumber()).isNull();
        assertThat(User.adminProfessor("root", "h", "Root", "r@example.com").getStudentNumber()).isNull();
    }

    @Test
    void changePasswordHashReplacesTheHash() {
        User user = User.professor("p", "old", "Prof", "p@example.com");

        user.changePasswordHash("new");

        assertThat(user.getPasswordHash()).isEqualTo("new");
        assertThatThrownBy(() -> user.changePasswordHash(" ")).isInstanceOf(IllegalArgumentException.class);
    }
}
