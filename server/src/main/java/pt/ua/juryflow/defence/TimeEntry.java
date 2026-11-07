package pt.ua.juryflow.defence;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** Minutes planned and used by one party (a student, the jury questions, the deliberation). */
@Embeddable
public class TimeEntry {

    @Column(nullable = false, length = 200)
    private String party;

    @Column(name = "planned_min", nullable = false)
    private int plannedMin;

    @Column(name = "used_min", nullable = false)
    private int usedMin;

    protected TimeEntry() {
        // required by JPA
    }

    public TimeEntry(String party, int plannedMin, int usedMin) {
        this.party = party;
        this.plannedMin = plannedMin;
        this.usedMin = usedMin;
    }

    public String getParty() {
        return party;
    }

    public int getPlannedMin() {
        return plannedMin;
    }

    public int getUsedMin() {
        return usedMin;
    }
}
