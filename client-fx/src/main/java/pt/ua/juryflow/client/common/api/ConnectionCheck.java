package pt.ua.juryflow.client.common.api;

/** What a connection test found, with the sentence to show the user. */
public enum ConnectionCheck {

    CONNECTED("Connected. JuryFlow answered at this address."),
    CANNOT_REACH("Cannot reach this address. Check the address and your network, then try again."),
    NOT_JURYFLOW("This address answered, but it is not a JuryFlow server. Check the address."),
    CERTIFICATE("The security certificate of this server is not trusted. Ask whoever runs the server to fix it."),
    DATABASE_DOWN("The JuryFlow server answered, but its database is not running. Ask whoever runs the server.");

    private final String message;

    ConnectionCheck(String message) {
        this.message = message;
    }

    public String message() {
        return message;
    }

    public boolean isConnected() {
        return this == CONNECTED;
    }
}
