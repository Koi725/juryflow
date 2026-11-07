package pt.ua.juryflow.audit;

/** Why a login attempt failed. The client always sees the same 401, the audit log keeps the difference. */
public enum FailureReason {
    UNKNOWN_USER,
    WRONG_PASSWORD,
    INACTIVE_USER,
    RATE_LIMITED
}
