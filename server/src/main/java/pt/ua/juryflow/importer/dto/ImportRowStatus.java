package pt.ua.juryflow.importer.dto;

public enum ImportRowStatus {
    /** A new student account was created (or, in a dry run, would be). */
    CREATED,
    /** The student number already has an account; no account was created. */
    SKIPPED_EXISTING,
    /** The row is invalid or conflicts with other data; see the message. */
    ERROR
}
