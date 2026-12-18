package pt.ua.juryflow.client.local;

/** The local server could not be started; the message is meant for the user. */
public class LocalServerException extends RuntimeException {

    public LocalServerException(String message) {
        super(message);
    }

    public LocalServerException(String message, Throwable cause) {
        super(message, cause);
    }
}
