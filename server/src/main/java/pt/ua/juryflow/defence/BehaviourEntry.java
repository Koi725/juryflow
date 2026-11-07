package pt.ua.juryflow.defence;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public class BehaviourEntry {

    @Column(name = "student_id", nullable = false)
    private Long studentId;

    @Column(nullable = false, length = 1000)
    private String note;

    protected BehaviourEntry() {
        // required by JPA
    }

    public BehaviourEntry(Long studentId, String note) {
        this.studentId = studentId;
        this.note = note == null ? "" : note.trim();
    }

    public Long getStudentId() {
        return studentId;
    }

    public String getNote() {
        return note;
    }
}
