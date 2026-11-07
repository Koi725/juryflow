package pt.ua.juryflow.project;

/** Who may do what with a project. Pure rules, no I/O. */
public final class ProjectPolicy {

    private ProjectPolicy() {
    }

    /** Students see only their own project; every professor can read projects (they evaluate proposals). */
    public static boolean canView(ProjectRelations r) {
        return r.professor() || r.member();
    }

    /** Any professor may start an evaluation and decide on a proposal. */
    public static boolean canEvaluate(ProjectRelations r) {
        return r.professor();
    }

    public static boolean canEditProposal(ProjectRelations r) {
        return r.student() && r.member();
    }

    public static boolean canSubmitDeliverable(ProjectRelations r) {
        return r.student() && r.member();
    }

    /** Files and the deliverable list: the group, the supervisor, the jury and administrators. */
    public static boolean canReadDeliverables(ProjectRelations r) {
        return r.member() || r.supervisor() || r.jury() || (r.professor() && r.admin());
    }

    /** Only the supervisor of this very project acknowledges or comments on deliverables. */
    public static boolean canReviewDeliverables(ProjectRelations r) {
        return r.professor() && r.supervisor();
    }

    public static boolean canSchedule(ProjectRelations r) {
        return r.professor() && (r.supervisor() || r.admin());
    }

    /** The defence record, grading sheet and minutes can be read by jury, supervisor and administrators. */
    public static boolean canReadDefenceRecord(ProjectRelations r) {
        return r.professor() && (r.jury() || r.supervisor() || r.admin());
    }

    public static boolean canRecordSession(ProjectRelations r) {
        return r.professor() && r.jury();
    }

    public static boolean canGrade(ProjectRelations r) {
        return r.professor() && r.jury();
    }

    public static boolean canClose(ProjectRelations r) {
        return r.professor() && (r.jury() || r.admin());
    }
}
