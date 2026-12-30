package pt.ua.juryflow.client.common.config;

import pt.ua.juryflow.client.common.config.AppConfig.Mode;

/**
 * Where the user chose to connect: LOCAL (bundled server on this computer) or REMOTE (a server address).
 *
 * @param serverUrl the address in REMOTE mode; null in LOCAL mode
 */
public record ConnectionChoice(Mode mode, String serverUrl) {

    public static ConnectionChoice local() {
        return new ConnectionChoice(Mode.LOCAL, null);
    }

    public static ConnectionChoice remote(String serverUrl) {
        return new ConnectionChoice(Mode.REMOTE, serverUrl);
    }
}
