package pt.ua.juryflow.project;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import pt.ua.juryflow.edition.Course;
import pt.ua.juryflow.edition.Edition;
import pt.ua.juryflow.user.User;

class ProjectTest {

    private final Edition edition = new Edition(new Course("PRJ", "Project"), "2025/2026");
    private int counter;

    private User student() {
        counter++;
        User user = User.student("s" + counter, "h", "Student " + counter, "s" + counter + "@example.com", "N" + counter);
        ReflectionTestUtils.setField(user, "id", (long) counter);
        return user;
    }

    private User professor() {
        User user = User.professor("p", "h", "Prof", "p@example.com");
        ReflectionTestUtils.setField(user, "id", 99L);
        return user;
    }

    private Project proposal(User... students) {
        return Project.propose(edition, students[0], "Theme", "Summary", List.of(students));
    }

    @Test
    void aNewProposalIsProposedWithActiveMembers() {
        User ana = student();
        User bruno = student();

        Project project = proposal(ana, bruno);

        assertThat(project.getState()).isEqualTo(WorkflowState.PROPOSED);
        assertThat(project.getStudents()).containsExactly(ana, bruno);
        assertThat(project.getMembers()).allMatch(ProjectMember::isActive);
        assertThat(project.hasMember(ana.getId())).isTrue();
        assertThat(project.hasMember(77L)).isFalse();
    }

    @Test
    void groupsHaveTwoToFiveDistinctStudents() {
        User a = student();
        assertThatThrownBy(() -> proposal(a)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> proposal(a, a)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> proposal(a, student(), student(), student(), student(), student()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(proposal(a, student(), student(), student(), student()).getMembers()).hasSize(5);
    }

    @Test
    void professorsCannotBeMembersAndTextMustNotBeBlank() {
        User a = student();
        assertThatThrownBy(() -> Project.propose(edition, a, "Theme", "Summary", List.of(a, professor())))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Project.propose(edition, a, " ", "Summary", List.of(a, student())))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Project.propose(edition, a, "Theme", "", List.of(a, student())))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void stateChangesOnlyFollowTheStateMachine() {
        Project project = proposal(student(), student());

        assertThatThrownBy(() -> project.moveTo(WorkflowState.APPROVED)).isInstanceOf(IllegalTransitionException.class);
        assertThat(project.getState()).isEqualTo(WorkflowState.PROPOSED);

        project.moveTo(WorkflowState.UNDER_EVALUATION);
        assertThat(project.getState()).isEqualTo(WorkflowState.UNDER_EVALUATION);
    }

    @Test
    void rewriteIsOnlyPossibleWhileChangesAreRequested() {
        User a = student();
        User b = student();
        User c = student();
        Project project = proposal(a, b);
        assertThatThrownBy(() -> project.rewrite("New", "New summary", List.of(a, b, c)))
                .isInstanceOf(IllegalTransitionException.class);

        project.moveTo(WorkflowState.UNDER_EVALUATION);
        project.moveTo(WorkflowState.CHANGES_REQUESTED);
        project.recordReviewComment("Add a student");
        project.rewrite("New", "New summary", List.of(a, c));

        assertThat(project.getTheme()).isEqualTo("New");
        assertThat(project.getStudents()).containsExactly(a, c);
        assertThat(project.getReviewComment()).isNull();
    }

    @Test
    void rejectingFreesTheStudents() {
        Project project = proposal(student(), student());

        project.releaseStudents();

        assertThat(project.getMembers()).noneMatch(ProjectMember::isActive);
    }

    @Test
    void theSupervisorMustBeAProfessor() {
        Project project = proposal(student(), student());
        User prof = professor();

        project.assignSupervisor(prof);

        assertThat(project.isSupervisedBy(99L)).isTrue();
        assertThat(project.isSupervisedBy(1L)).isFalse();
        assertThatThrownBy(() -> project.assignSupervisor(student())).isInstanceOf(IllegalArgumentException.class);
    }
}
