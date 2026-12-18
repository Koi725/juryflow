package pt.ua.juryflow.client.common.config;

/** A configuration problem with a message that can be shown to the user. */
public class ConfigException extends RuntimeException {

    public ConfigException(String message) {
        super(message);
    }

    public ConfigException(String message, Throwable cause) {
        super(message, cause);
    }
}
