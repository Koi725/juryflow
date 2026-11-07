package pt.ua.juryflow.defence;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

@Embeddable
public class AttendanceEntry {

    @Column(name = "person_id", nullable = false)
    private Long personId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private ParticipantRole role;

    @Column(nullable = false)
    private boolean present;

    protected AttendanceEntry() {
        // required by JPA
    }

    public AttendanceEntry(Long personId, ParticipantRole role, boolean present) {
        this.personId = personId;
        this.role = role;
        this.present = present;
    }

    public Long getPersonId() {
        return personId;
    }

    public ParticipantRole getRole() {
        return role;
    }

    public boolean isPresent() {
        return present;
    }
}
