package pt.ua.juryflow.project;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.Immutable;
import pt.ua.juryflow.user.User;

/** One row of a project's history. Rows are never updated or deleted (the database enforces it too). */
@Entity
@Immutable
@Table(name = "project_events")
public class ProjectEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false, updatable = false)
    private Project project;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "actor_id", nullable = false, updatable = false)
    private User actor;

    @Column(nullable = false, updatable = false, length = 200)
    private String action;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_state", updatable = false, length = 30)
    private WorkflowState fromState;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_state", updatable = false, length = 30)
    private WorkflowState toState;

    @Column(updatable = false, length = 1000)
    private String comment;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ProjectEvent() {
        // required by JPA
    }

    ProjectEvent(
            Project project,
            User actor,
            String action,
            WorkflowState fromState,
            WorkflowState toState,
            String comment,
            Instant at) {
        this.project = project;
        this.actor = actor;
        this.action = action;
        this.fromState = fromState;
        this.toState = toState;
        this.comment = comment == null || comment.isBlank() ? null : comment.trim();
        this.createdAt = at;
    }

    public Long getId() {
        return id;
    }

    public Project getProject() {
        return project;
    }

    public User getActor() {
        return actor;
    }

    public String getAction() {
        return action;
    }

    public WorkflowState getFromState() {
        return fromState;
    }

    public WorkflowState getToState() {
        return toState;
    }

    public String getComment() {
        return comment;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
