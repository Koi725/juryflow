package pt.ua.juryflow.edition;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import pt.ua.juryflow.common.base.AuditedEntity;
import pt.ua.juryflow.user.Role;
import pt.ua.juryflow.user.User;

/** A student taking part in one edition. A student can be enrolled in many editions, once each. */
@Entity
@Table(name = "edition_students")
public class EditionEnrolment extends AuditedEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "edition_id", nullable = false)
    private Edition edition;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private User student;

    protected EditionEnrolment() {
        // required by JPA
    }

    public EditionEnrolment(Edition edition, User student) {
        if (edition == null) {
            throw new IllegalArgumentException("edition must not be null");
        }
        if (student == null || student.getRole() != Role.STUDENT) {
            throw new IllegalArgumentException("only students can be enrolled in an edition");
        }
        this.edition = edition;
        this.student = student;
    }

    public Edition getEdition() {
        return edition;
    }

    public User getStudent() {
        return student;
    }
}
