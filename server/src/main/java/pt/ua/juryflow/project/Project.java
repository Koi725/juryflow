package pt.ua.juryflow.project;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import pt.ua.juryflow.common.base.AuditedEntity;
import pt.ua.juryflow.edition.Edition;
import pt.ua.juryflow.user.Role;
import pt.ua.juryflow.user.User;

/** A group project of one edition. Its state only changes through {@link #moveTo}, which enforces the state machine. */
@Entity
@Table(name = "projects")
public class Project extends AuditedEntity {

    public static final int GROUP_MIN = 2;
    public static final int GROUP_MAX = 5;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "edition_id", nullable = false)
    private Edition edition;

    @Column(nullable = false, length = 120)
    private String theme;

    @Column(nullable = false, length = 1500)
    private String summary;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private WorkflowState state;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "supervisor_id")
    private User supervisor;

    @Column(name = "review_comment", length = 1000)
    private String reviewComment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by", nullable = false)
    private User createdBy;

    @OneToMany(mappedBy = "project", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<ProjectMember> members = new ArrayList<>();

    protected Project() {
        // required by JPA
    }

    private Project(Edition edition, User author, String theme, String summary) {
        if (edition == null || author == null) {
            throw new IllegalArgumentException("edition and author are required");
        }
        this.edition = edition;
        this.createdBy = author;
        this.state = WorkflowState.PROPOSED;
        describe(theme, summary);
    }

    /** A new proposal in state PROPOSED. */
    public static Project propose(Edition edition, User author, String theme, String summary, List<User> students) {
        Project project = new Project(edition, author, theme, summary);
        project.replaceMembers(students);
        return project;
    }

    /** Edit after "changes requested". The caller then moves the project back to PROPOSED. */
    public void rewrite(String theme, String summary, List<User> students) {
        if (state != WorkflowState.CHANGES_REQUESTED) {
            throw new IllegalTransitionException(state, WorkflowState.PROPOSED);
        }
        describe(theme, summary);
        replaceMembers(students);
        this.reviewComment = null;
    }

    /** The only way to change the state: refuses anything the state machine does not allow. */
    void moveTo(WorkflowState next) {
        ProjectWorkflow.requireTransition(state, next);
        this.state = next;
    }

    public void assignSupervisor(User professor) {
        if (professor == null || professor.getRole() != Role.PROFESSOR) {
            throw new IllegalArgumentException("the supervisor must be a professor");
        }
        this.supervisor = professor;
    }

    public void recordReviewComment(String comment) {
        this.reviewComment = comment;
    }

    /** A rejected proposal frees its students so they can join another group. */
    public void releaseStudents() {
        members.forEach(ProjectMember::release);
    }

    private void describe(String theme, String summary) {
        if (theme == null || theme.isBlank() || summary == null || summary.isBlank()) {
            throw new IllegalArgumentException("theme and summary must not be blank");
        }
        this.theme = theme.trim();
        this.summary = summary.trim();
    }

    /** Keeps members that stay, removes the others and adds the new ones (avoids delete/insert clashes). */
    private void replaceMembers(List<User> students) {
        Set<User> distinct = new HashSet<>();
        for (User student : students) {
            if (student.getRole() != Role.STUDENT || !distinct.add(student)) {
                throw new IllegalArgumentException("members must be distinct students");
            }
        }
        if (students.size() < GROUP_MIN || students.size() > GROUP_MAX) {
            throw new IllegalArgumentException("a group has " + GROUP_MIN + " to " + GROUP_MAX + " students");
        }
        Set<User> wanted = new HashSet<>(students);
        members.removeIf(member -> !wanted.contains(member.getStudent()));
        Set<User> present = new HashSet<>();
        members.forEach(member -> present.add(member.getStudent()));
        for (User student : students) {
            if (!present.contains(student)) {
                members.add(new ProjectMember(this, student));
            }
        }
    }

    public boolean hasMember(Long userId) {
        return members.stream().anyMatch(member -> member.getStudent().getId().equals(userId));
    }

    public boolean isSupervisedBy(Long userId) {
        return supervisor != null && supervisor.getId().equals(userId);
    }

    public Edition getEdition() {
        return edition;
    }

    public String getTheme() {
        return theme;
    }

    public String getSummary() {
        return summary;
    }

    public WorkflowState getState() {
        return state;
    }

    public User getSupervisor() {
        return supervisor;
    }

    public String getReviewComment() {
        return reviewComment;
    }

    public User getCreatedBy() {
        return createdBy;
    }

    public List<ProjectMember> getMembers() {
        return List.copyOf(members);
    }

    public List<User> getStudents() {
        return members.stream().map(ProjectMember::getStudent).toList();
    }
}
