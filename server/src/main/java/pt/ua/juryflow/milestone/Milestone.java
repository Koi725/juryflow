package pt.ua.juryflow.milestone;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import pt.ua.juryflow.common.base.AuditedEntity;
import pt.ua.juryflow.edition.Edition;

/** A deliverable deadline within an edition. Milestones are ordered by position. */
@Entity
@Table(name = "milestones")
public class Milestone extends AuditedEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "edition_id", nullable = false)
    private Edition edition;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(nullable = false, length = 2000)
    private String description;

    @Column(nullable = false)
    private Instant deadline;

    @Column(nullable = false)
    private int position;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private MilestoneType type;

    protected Milestone() {
        // required by JPA
    }

    public Milestone(
            Edition edition, String name, String description, Instant deadline, int position, MilestoneType type) {
        if (edition == null) {
            throw new IllegalArgumentException("edition must not be null");
        }
        this.edition = edition;
        update(name, description, deadline, position, type);
    }

    public void update(String name, String description, Instant deadline, int position, MilestoneType type) {
        if (type == null) {
            throw new IllegalArgumentException("type must not be null");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name must not be blank");
        }
        if (deadline == null) {
            throw new IllegalArgumentException("deadline must not be null");
        }
        if (position < 1) {
            throw new IllegalArgumentException("position must be at least 1");
        }
        this.name = name.trim();
        this.description = description == null ? "" : description.trim();
        this.deadline = deadline;
        this.position = position;
        this.type = type;
    }

    public Edition getEdition() {
        return edition;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public Instant getDeadline() {
        return deadline;
    }

    public int getPosition() {
        return position;
    }

    public MilestoneType getType() {
        return type;
    }

    public boolean isFinal() {
        return type == MilestoneType.FINAL;
    }
}
