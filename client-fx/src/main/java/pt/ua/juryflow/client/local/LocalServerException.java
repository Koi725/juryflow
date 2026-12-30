package pt.ua.juryflow.client.local;

/** The local server could not be started; the message is meant for the log, {@link StartupProblem} for the user. */
public class LocalServerException extends RuntimeException {

    private final StartupProblem.Kind kind;

    public LocalServerException(String message) {
        this(message, (StartupProblem.Kind) null);
    }

    public LocalServerException(String message, Throwable cause) {
        super(message, cause);
        this.kind = null;
    }

    public LocalServerException(String message, StartupProblem.Kind kind) {
        super(message);
        this.kind = kind;
    }

    /** What went wrong, or null when the code did not classify it. */
    public StartupProblem.Kind kind() {
        return kind;
    }
}
