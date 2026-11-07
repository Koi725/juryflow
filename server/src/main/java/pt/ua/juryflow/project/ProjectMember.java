package pt.ua.juryflow.project;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import pt.ua.juryflow.common.base.AuditedEntity;
import pt.ua.juryflow.edition.Edition;
import pt.ua.juryflow.user.User;

/** A student in a project's group. While {@code active} the student cannot join another project of the edition. */
@Entity
@Table(name = "project_members")
public class ProjectMember extends AuditedEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "edition_id", nullable = false)
    private Edition edition;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private User student;

    @Column(nullable = false)
    private boolean active;

    protected ProjectMember() {
        // required by JPA
    }

    ProjectMember(Project project, User student) {
        this.project = project;
        this.edition = project.getEdition();
        this.student = student;
        this.active = true;
    }

    void release() {
        this.active = false;
    }

    public Project getProject() {
        return project;
    }

    public User getStudent() {
        return student;
    }

    public boolean isActive() {
        return active;
    }
}
