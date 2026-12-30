package pt.ua.juryflow.audit;

/** What an administrator changed. Stored by name, so never rename a value. */
public enum AdminChangeKind {
    USER_CREATED,
    USER_DEACTIVATED,
    USER_REACTIVATED,
    ADMIN_GRANTED,
    ADMIN_REVOKED,
    PASSWORD_RESET,
    EDITION_CREATED,
    EDITION_UPDATED,
    EDITION_DELETED,
    MILESTONE_CHANGED,
    CRITERIA_CHANGED,
    ENROLMENT_CHANGED,
    STUDENT_IMPORT
}
