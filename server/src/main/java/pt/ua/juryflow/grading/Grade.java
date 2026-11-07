package pt.ua.juryflow.grading;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import pt.ua.juryflow.common.base.AuditedEntity;

/** One score: one jury member, one student, one criterion. */
@Entity
@Table(name = "grades")
public class Grade extends AuditedEntity {

    @Column(name = "defence_id", nullable = false, updatable = false)
    private Long defenceId;

    @Column(name = "jury_member_id", nullable = false, updatable = false)
    private Long juryMemberId;

    @Column(name = "student_id", nullable = false, updatable = false)
    private Long studentId;

    @Column(name = "criterion_id", nullable = false, updatable = false)
    private Long criterionId;

    @Column(nullable = false, precision = 6, scale = 2)
    private BigDecimal score;

    protected Grade() {
        // required by JPA
    }

    public Grade(Long defenceId, Long juryMemberId, Long studentId, Long criterionId, BigDecimal score) {
        this.defenceId = defenceId;
        this.juryMemberId = juryMemberId;
        this.studentId = studentId;
        this.criterionId = criterionId;
        this.score = score;
    }

    public Long getJuryMemberId() {
        return juryMemberId;
    }

    public Long getStudentId() {
        return studentId;
    }

    public Long getCriterionId() {
        return criterionId;
    }

    public BigDecimal getScore() {
        return score;
    }
}
