package pt.ua.juryflow.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.Immutable;

/** One change made by an administrator. Rows are never updated or deleted (the database enforces it too). */
@Entity
@Immutable
@Table(name = "admin_changes")
public class AdminChange {

    static final int USERNAME_MAX = 100;
    static final int TARGET_TYPE_MAX = 30;
    static final int TARGET_LABEL_MAX = 200;
    static final int SUMMARY_MAX = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "actor_id", nullable = false, updatable = false)
    private Long actorId;

    @Column(name = "actor_username", nullable = false, updatable = false, length = USERNAME_MAX)
    private String actorUsername;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 40)
    private AdminChangeKind kind;

    @Column(name = "target_type", nullable = false, updatable = false, length = TARGET_TYPE_MAX)
    private String targetType;

    @Column(name = "target_id", updatable = false)
    private Long targetId;

    @Column(name = "target_label", updatable = false, length = TARGET_LABEL_MAX)
    private String targetLabel;

    @Column(nullable = false, updatable = false, length = SUMMARY_MAX)
    private String summary;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    protected AdminChange() {
        // required by JPA
    }

    private AdminChange(Long actorId, String actorUsername, AdminChangeKind kind, String targetType, Long targetId,
            String targetLabel, String summary, Instant occurredAt) {
        this.actorId = actorId;
        this.actorUsername = actorUsername;
        this.kind = kind;
        this.targetType = targetType;
        this.targetId = targetId;
        this.targetLabel = targetLabel;
        this.summary = summary;
        this.occurredAt = occurredAt;
    }

    /**
     * The only way to create a record. {@code targetId} and {@code targetLabel} are optional (a bulk import has no
     * single target); everything else is required and the texts must fit their columns.
     */
    public static AdminChange of(Long actorId, String actorUsername, AdminChangeKind kind, String targetType,
            Long targetId, String targetLabel, String summary, Instant occurredAt) {
        if (actorId == null) {
            throw new IllegalArgumentException("actor is required");
        }
        String username = requireText(actorUsername, "actor username", USERNAME_MAX);
        if (kind == null) {
            throw new IllegalArgumentException("kind is required");
        }
        String type = requireText(targetType, "target type", TARGET_TYPE_MAX);
        String label = targetLabel == null || targetLabel.isBlank() ? null : requireText(targetLabel, "target label", TARGET_LABEL_MAX);
        String text = requireText(summary, "summary", SUMMARY_MAX);
        if (occurredAt == null) {
            throw new IllegalArgumentException("time is required");
        }
        return new AdminChange(actorId, username, kind, type, targetId, label, text, occurredAt);
    }

    private static String requireText(String value, String name, int max) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " is required");
        }
        String text = value.strip();
        if (text.length() > max) {
            throw new IllegalArgumentException(name + " is longer than " + max + " characters");
        }
        return text;
    }

    public Long getId() {
        return id;
    }

    public Long getActorId() {
        return actorId;
    }

    public String getActorUsername() {
        return actorUsername;
    }

    public AdminChangeKind getKind() {
        return kind;
    }

    public String getTargetType() {
        return targetType;
    }

    public Long getTargetId() {
        return targetId;
    }

    public String getTargetLabel() {
        return targetLabel;
    }

    public String getSummary() {
        return summary;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }
}
