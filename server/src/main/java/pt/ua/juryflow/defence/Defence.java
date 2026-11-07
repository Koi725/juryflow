package pt.ua.juryflow.defence;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import pt.ua.juryflow.common.base.AuditedEntity;
import pt.ua.juryflow.project.Project;
import pt.ua.juryflow.user.Role;
import pt.ua.juryflow.user.User;

/** The defence of one project: when, where and the jury of exactly three distinct professors. */
@Entity
@Table(name = "defences")
public class Defence extends AuditedEntity {

    public static final int JURY_SIZE = 3;
    public static final int DURATION_MIN = 15;
    public static final int DURATION_MAX = 180;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(name = "duration_min", nullable = false)
    private int durationMin;

    @Column(nullable = false, length = 60)
    private String room;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "scheduled_by", nullable = false)
    private User scheduledBy;

    @OneToMany(mappedBy = "defence", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<DefenceJuryMember> jury = new ArrayList<>();

    protected Defence() {
        // required by JPA
    }

    public Defence(Project project, Instant startsAt, int durationMin, String room, User scheduledBy, List<User> jury) {
        if (project == null || scheduledBy == null) {
            throw new IllegalArgumentException("project and scheduler are required");
        }
        this.project = project;
        reschedule(startsAt, durationMin, room, scheduledBy, jury);
    }

    public void reschedule(Instant startsAt, int durationMin, String room, User scheduledBy, List<User> newJury) {
        if (startsAt == null || room == null || room.trim().length() < 2) {
            throw new IllegalArgumentException("start and room are required");
        }
        if (durationMin < DURATION_MIN || durationMin > DURATION_MAX) {
            throw new IllegalArgumentException("duration must be " + DURATION_MIN + " to " + DURATION_MAX + " minutes");
        }
        Set<User> distinct = new HashSet<>(newJury);
        if (newJury.size() != JURY_SIZE || distinct.size() != JURY_SIZE
                || newJury.stream().anyMatch(member -> member.getRole() != Role.PROFESSOR)) {
            throw new IllegalArgumentException("the jury is exactly " + JURY_SIZE + " distinct professors");
        }
        this.startsAt = startsAt;
        this.durationMin = durationMin;
        this.room = room.trim();
        this.scheduledBy = scheduledBy;
        jury.removeIf(member -> !distinct.contains(member.getProfessor()));
        Set<User> present = new HashSet<>();
        jury.forEach(member -> present.add(member.getProfessor()));
        for (User professor : newJury) {
            if (!present.contains(professor)) {
                jury.add(new DefenceJuryMember(this, professor));
            }
        }
    }

    public Instant endsAt() {
        return startsAt.plus(Duration.ofMinutes(durationMin));
    }

    /** True when the two time slots share any moment (touching end and start do not overlap). */
    public boolean overlaps(Instant otherStart, Instant otherEnd) {
        return startsAt.isBefore(otherEnd) && otherStart.isBefore(endsAt());
    }

    public boolean hasJuryMember(Long userId) {
        return jury.stream().anyMatch(member -> member.getProfessor().getId().equals(userId));
    }

    public Project getProject() {
        return project;
    }

    public Instant getStartsAt() {
        return startsAt;
    }

    public int getDurationMin() {
        return durationMin;
    }

    public String getRoom() {
        return room;
    }

    public List<User> getJury() {
        return jury.stream().map(DefenceJuryMember::getProfessor).toList();
    }
}
