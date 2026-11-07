package pt.ua.juryflow.grading;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import pt.ua.juryflow.common.base.AuditedEntity;

/** A jury member's sheet is locked once this row exists. */
@Entity
@Table(name = "jury_submissions")
public class JurySubmission extends AuditedEntity {

    @Column(name = "defence_id", nullable = false, updatable = false)
    private Long defenceId;

    @Column(name = "jury_member_id", nullable = false, updatable = false)
    private Long juryMemberId;

    @Column(name = "submitted_at", nullable = false, updatable = false)
    private Instant submittedAt;

    protected JurySubmission() {
        // required by JPA
    }

    public JurySubmission(Long defenceId, Long juryMemberId, Instant submittedAt) {
        this.defenceId = defenceId;
        this.juryMemberId = juryMemberId;
        this.submittedAt = submittedAt;
    }

    public Long getJuryMemberId() {
        return juryMemberId;
    }
}
