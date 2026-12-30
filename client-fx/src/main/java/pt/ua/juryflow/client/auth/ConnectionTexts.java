package pt.ua.juryflow.client.auth;

import pt.ua.juryflow.client.common.config.AppConfig.Mode;
import pt.ua.juryflow.client.common.config.ConnectionChoice;

/** The plain words of the connect view and the login screen. */
public final class ConnectionTexts {

    public static final String THIS_COMPUTER = "On this computer";
    public static final String SESSION_ENDED = "Your session ended. Please sign in again.";
    public static final String HTTP_WARNING_TITLE = "This address is not secure";

    private ConnectionTexts() {
    }

    /** Where the app is connected, for the login screen. */
    public static String target(ConnectionChoice choice) {
        return choice.mode() == Mode.LOCAL ? THIS_COMPUTER : choice.serverUrl();
    }
}
