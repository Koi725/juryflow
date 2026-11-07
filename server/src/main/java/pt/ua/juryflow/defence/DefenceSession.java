package pt.ua.juryflow.defence;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import pt.ua.juryflow.common.base.AuditedEntity;

/** The record of a defence session: who was there, time used per party and behaviour notes per student. */
@Entity
@Table(name = "defence_sessions")
public class DefenceSession extends AuditedEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "defence_id", nullable = false)
    private Defence defence;

    @Column(nullable = false)
    private boolean closed;

    @Column(name = "closed_at")
    private Instant closedAt;

    @ElementCollection(fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT)
    @CollectionTable(name = "session_attendance", joinColumns = @JoinColumn(name = "session_id"))
    private List<AttendanceEntry> attendance = new ArrayList<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT)
    @CollectionTable(name = "session_times", joinColumns = @JoinColumn(name = "session_id"))
    @OrderColumn(name = "position")
    private List<TimeEntry> times = new ArrayList<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT)
    @CollectionTable(name = "session_behaviour", joinColumns = @JoinColumn(name = "session_id"))
    private List<BehaviourEntry> behaviour = new ArrayList<>();

    protected DefenceSession() {
        // required by JPA
    }

    public DefenceSession(Defence defence) {
        this.defence = defence;
    }

    /** Replaces the whole record. A closed session is final. */
    public void record(List<AttendanceEntry> attendance, List<TimeEntry> times, List<BehaviourEntry> behaviour) {
        if (closed) {
            throw new IllegalStateException("the session is closed");
        }
        this.attendance.clear();
        this.attendance.addAll(attendance);
        this.times.clear();
        this.times.addAll(times);
        this.behaviour.clear();
        this.behaviour.addAll(behaviour);
    }

    public void close(Instant at) {
        if (closed) {
            throw new IllegalStateException("the session is already closed");
        }
        this.closed = true;
        this.closedAt = at;
    }

    public boolean isClosed() {
        return closed;
    }

    public Defence getDefence() {
        return defence;
    }

    public List<AttendanceEntry> getAttendance() {
        return List.copyOf(attendance);
    }

    public List<TimeEntry> getTimes() {
        return List.copyOf(times);
    }

    public List<BehaviourEntry> getBehaviour() {
        return List.copyOf(behaviour);
    }
}
