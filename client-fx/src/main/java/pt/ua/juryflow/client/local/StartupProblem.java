package pt.ua.juryflow.client.local;

import java.net.ConnectException;
import java.net.UnknownHostException;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpTimeoutException;
import java.util.Locale;
import javax.net.ssl.SSLException;
import pt.ua.juryflow.client.common.config.ConfigException;

/**
 * A startup failure in plain words: a title, one line on what to do and a kind.
 * Never contains exception text, class names or stack lines.
 */
public record StartupProblem(Kind kind, String title, String advice) {

    public enum Kind { SERVER_DOWN, DATABASE_DOWN, WRONG_ADDRESS, TIMEOUT, SETTINGS, OTHER }

    public static StartupProblem of(Kind kind) {
        return switch (kind) {
            case SERVER_DOWN -> new StartupProblem(kind, "The JuryFlow server is not running.",
                    "Check that the server is switched on, then press Retry.");
            case DATABASE_DOWN -> new StartupProblem(kind, "The server cannot reach its database.",
                    "Start PostgreSQL and check the database settings, then press Retry.");
            case WRONG_ADDRESS -> new StartupProblem(kind, "JuryFlow cannot find a server at this address.",
                    "Check the address, or press Change connection to enter another one.");
            case TIMEOUT -> new StartupProblem(kind, "The server took too long to answer.",
                    "Wait a moment and press Retry. If it keeps happening, ask your administrator.");
            case SETTINGS -> new StartupProblem(kind, "JuryFlow is not set up correctly on this computer.",
                    "Press Change connection to choose again, or reinstall JuryFlow.");
            case OTHER -> new StartupProblem(kind, "JuryFlow could not start.",
                    "Press Retry. If it keeps happening, press Change connection.");
        };
    }

    /** Maps any startup failure to a problem; the exception text is only read to classify, never shown. */
    public static StartupProblem from(Throwable failure) {
        return of(classify(failure));
    }

    /** One text for the two lines, for places that show a single message. */
    public String message() {
        return title + " " + advice;
    }

    static Kind classify(Throwable failure) {
        for (Throwable t = failure; t != null; t = t.getCause() == t ? null : t.getCause()) {
            if (t instanceof LocalServerException e && e.kind() != null) {
                return e.kind();
            }
            if (t instanceof ConfigException) {
                return Kind.SETTINGS;
            }
            if (t instanceof HttpTimeoutException || t instanceof HttpConnectTimeoutException
                    || t instanceof java.util.concurrent.TimeoutException) {
                return Kind.TIMEOUT;
            }
            if (t instanceof UnknownHostException || t instanceof SSLException || t instanceof IllegalArgumentException) {
                return Kind.WRONG_ADDRESS;
            }
            if (t instanceof ConnectException) {
                return Kind.SERVER_DOWN;
            }
        }
        return Kind.OTHER;
    }

    /** Classifies the server log tail: PostgreSQL trouble means DATABASE_DOWN, otherwise null. */
    static Kind fromLog(String tail) {
        String lower = tail.toLowerCase(Locale.ROOT);
        if (lower.contains("connection refused") || lower.contains("connection to") && lower.contains("refused")
                || lower.contains("the connection attempt failed")
                || lower.contains("unknownhostexception") || lower.contains("password authentication failed")
                || lower.contains("database \"") && lower.contains("does not exist")) {
            return Kind.DATABASE_DOWN;
        }
        return null;
    }

    /** Classifies the {@link HealthProbe} reason for an unreachable address. */
    static Kind fromProbe(String reason) {
        if (reason == null) {
            return Kind.SERVER_DOWN;
        }
        if (reason.contains("Timeout")) {
            return Kind.TIMEOUT;
        }
        if (reason.contains("UnknownHost") || reason.contains("IllegalArgument") || reason.contains("SSL")) {
            return Kind.WRONG_ADDRESS;
        }
        return Kind.SERVER_DOWN;
    }
}
