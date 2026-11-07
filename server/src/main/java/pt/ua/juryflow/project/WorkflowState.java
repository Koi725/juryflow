package pt.ua.juryflow.project;

/** Where a project is in its life. Names match the client and docs/domain.md. */
public enum WorkflowState {
    PROPOSED,
    UNDER_EVALUATION,
    CHANGES_REQUESTED,
    REJECTED,
    APPROVED,
    SUPERVISOR_ASSIGNED,
    IN_PROGRESS,
    FINAL_SUBMITTED,
    DEFENCE_SCHEDULED,
    DEFENDED,
    GRADED,
    CLOSED;

    /** A rejected project frees its students; every other state keeps them bound to the project. */
    public boolean occupiesStudents() {
        return this != REJECTED;
    }

    /** States in which the defence has happened and minutes can be produced. */
    public boolean hasDefenceTakenPlace() {
        return this == DEFENDED || this == GRADED || this == CLOSED;
    }

    /** States in which students may still submit deliverables. */
    public boolean acceptsDeliverables() {
        return this == SUPERVISOR_ASSIGNED || this == IN_PROGRESS;
    }
}
