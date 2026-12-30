package pt.ua.juryflow.client.common.ui;

/**
 * Every screen of the shell: its view (FXML under resources fxml/), title, help entry, audience and menu group.
 * A null group keeps the screen out of the menu (it is opened from another screen).
 */
public enum Screen {
    STUDENT_DASHBOARD("dashboard/student-dashboard", "Dashboard", "studentDashboard", Audience.STUDENT, "My project"),
    PROPOSAL_FORM("project/proposal-form", "Proposal", "proposalForm", Audience.STUDENT, "My project"),
    PROJECT_DETAIL("project/project-detail", "Project", "projectDetail", Audience.STUDENT, "My project"),
    DELIVERABLE_SUBMISSION("deliverable/deliverable-submission", "Submit deliverable", "deliverableSubmission",
            Audience.STUDENT, "My project"),

    PROFESSOR_DASHBOARD("dashboard/professor-dashboard", "Dashboard", "professorDashboard", Audience.PROFESSOR, "Projects"),
    PROPOSAL_REVIEW("project/proposal-review", "Proposal review", "proposalReview", Audience.PROFESSOR, "Projects"),
    DELIVERABLE_REVIEW("deliverable/deliverable-review", "Deliverable review", "deliverableReview", Audience.PROFESSOR,
            "Projects"),
    EDITION_COMPARISON("comparison/edition-comparison", "Edition comparison", "editionComparison", Audience.PROFESSOR,
            "Projects"),
    DEFENCE_SCHEDULING("defence/defence-scheduling", "Scheduling and jury", "defenceScheduling", Audience.PROFESSOR,
            "Defences"),
    DEFENCE_SESSION("defence/defence-session", "Session record", "defenceSession", Audience.PROFESSOR, "Defences"),
    GRADING_SHEET("grading/grading-sheet", "Grading sheet", "gradingSheet", Audience.PROFESSOR, "Defences"),
    MINUTES("minutes/minutes-preview", "Defence minutes", "minutesPreview", Audience.PROFESSOR, "Defences"),
    PROJECT_STAFF("project/project-detail", "Project", "projectDetailStaff", Audience.PROFESSOR, null),

    ADMIN_DASHBOARD("dashboard/admin-dashboard", "Dashboard", "adminDashboard", Audience.ADMIN, "Administration"),
    EDITION_ADMIN("admin/edition-admin", "Editions", "editionAdmin", Audience.ADMIN, "Administration"),
    STUDENTS_ADMIN("admin/students-admin", "Students", "studentsAdmin", Audience.ADMIN, "Administration"),
    PROFESSORS_ADMIN("admin/professors-admin", "Professors", "professorsAdmin", Audience.ADMIN, "Administration"),
    LOGIN_ACTIVITY("admin/login-activity", "Login activity", "loginActivity", Audience.ADMIN, "Administration"),

    ACCOUNT("auth/change-password", "Change password", "account", Audience.EVERYONE, null);

    private final String view;
    private final String title;
    private final String helpKey;
    private final Audience audience;
    private final String menuGroup;

    Screen(String view, String title, String helpKey, Audience audience, String menuGroup) {
        this.view = view;
        this.title = title;
        this.helpKey = helpKey;
        this.audience = audience;
        this.menuGroup = menuGroup;
    }

    /** Resource path of the FXML file. */
    public String fxml() {
        return "/pt/ua/juryflow/client/fxml/" + view + ".fxml";
    }

    public String title() {
        return title;
    }

    public String helpKey() {
        return helpKey;
    }

    public Audience audience() {
        return audience;
    }

    public String menuGroup() {
        return menuGroup;
    }

    /** The first part of the breadcrumb: the menu group, or where a screen outside the menu belongs. */
    public String breadcrumbGroup() {
        if (menuGroup != null) {
            return menuGroup;
        }
        return this == ACCOUNT ? "Account" : "Projects";
    }

    public boolean inMenu() {
        return menuGroup != null;
    }

    /**
     * The list page a detail page belongs to, or null. A screen opened with a parameter (a project or a submission)
     * is a detail page; most go back to the same screen without one, which lists the items to pick from.
     */
    public Screen parent() {
        return switch (this) {
            case DEFENCE_SCHEDULING, DEFENCE_SESSION, GRADING_SHEET, MINUTES, DELIVERABLE_REVIEW -> this;
            case PROPOSAL_REVIEW, PROJECT_STAFF -> PROFESSOR_DASHBOARD;
            case DELIVERABLE_SUBMISSION -> PROJECT_DETAIL;
            default -> null;
        };
    }

    /** True when the screen opened with this parameter shows one item of a list (see {@link #parent()}). */
    public boolean isDetail(Object param) {
        return parent() != null && (param != null || this == PROJECT_STAFF);
    }

    /** The name of this screen used as a list ("Back to ..."). */
    public String listName() {
        return switch (this) {
            case DEFENCE_SESSION -> "Session records";
            case GRADING_SHEET -> "Grading sheets";
            case DELIVERABLE_REVIEW -> "Deliverable reviews";
            case PROJECT_DETAIL -> "My project";
            default -> title;
        };
    }
}
