package pt.ua.juryflow.client.common.config;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

/**
 * A server address typed by the user. https is always fine; plain http is fine for this computer only
 * ({@code localhost}, {@code 127.0.0.1}, {@code ::1}); any other http address is accepted but needs a warning first.
 *
 * @param url the cleaned address: trimmed, no trailing slash
 * @param needsWarning true for plain http to another computer
 */
public record ServerAddress(String url, boolean needsWarning) {

    public static final String WARNING = "This address does not use https. Anything you send, including your password, "
            + "can be read by others on the network. Only continue if you trust this network.";

    /** @throws ConfigException with a plain message when the address cannot be used */
    public static ServerAddress parse(String raw) {
        String text = raw == null ? "" : raw.trim();
        if (text.isEmpty()) {
            throw new ConfigException("Enter the address of your JuryFlow server, for example https://juryflow.example.com.");
        }
        while (text.endsWith("/")) {
            text = text.substring(0, text.length() - 1);
        }
        String lower = text.toLowerCase(Locale.ROOT);
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
            throw new ConfigException("The address must start with https:// (or http:// for this computer), "
                    + "for example https://juryflow.example.com.");
        }
        URI uri;
        try {
            uri = new URI(text);
        } catch (URISyntaxException e) {
            throw new ConfigException("This does not look like a web address. Check it and try again.");
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new ConfigException("This does not look like a web address. Check it and try again.");
        }
        boolean secure = lower.startsWith("https://");
        return new ServerAddress(text, !secure && !isThisComputer(host));
    }

    static boolean isThisComputer(String host) {
        String name = host.toLowerCase(Locale.ROOT);
        return name.equals("localhost") || name.equals("127.0.0.1") || name.equals("[::1]") || name.equals("::1");
    }
}
