package pt.ua.juryflow.grading;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import org.hibernate.annotations.Immutable;
import pt.ua.juryflow.common.base.AuditedEntity;

/** Snapshot of a student's result, written once when the project becomes GRADED and never changed. */
@Entity
@Immutable
@Table(name = "final_grades")
public class FinalGrade extends AuditedEntity {

    @Column(name = "project_id", nullable = false, updatable = false)
    private Long projectId;

    @Column(name = "defence_id", nullable = false, updatable = false)
    private Long defenceId;

    @Column(name = "student_id", nullable = false, updatable = false)
    private Long studentId;

    @Column(name = "final_grade", nullable = false, updatable = false, precision = 5, scale = 2)
    private BigDecimal finalGrade;

    @Column(name = "computed_at", nullable = false, updatable = false)
    private Instant computedAt;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "final_grade_members", joinColumns = @JoinColumn(name = "final_grade_id"))
    @MapKeyColumn(name = "jury_member_id")
    @Column(name = "member_grade", nullable = false, precision = 5, scale = 2)
    private Map<Long, BigDecimal> memberGrades = new HashMap<>();

    protected FinalGrade() {
        // required by JPA
    }

    public FinalGrade(
            Long projectId, Long defenceId, Long studentId, BigDecimal finalGrade,
            Map<Long, BigDecimal> memberGrades, Instant computedAt) {
        this.projectId = projectId;
        this.defenceId = defenceId;
        this.studentId = studentId;
        this.finalGrade = finalGrade;
        this.memberGrades = new HashMap<>(memberGrades);
        this.computedAt = computedAt;
    }

    public Long getProjectId() {
        return projectId;
    }

    public Long getStudentId() {
        return studentId;
    }

    public BigDecimal getFinalGrade() {
        return finalGrade;
    }

    public Map<Long, BigDecimal> getMemberGrades() {
        return Map.copyOf(memberGrades);
    }
}
