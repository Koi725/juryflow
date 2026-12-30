package pt.ua.juryflow.client.common.api;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import javax.net.ssl.SSLHandshakeException;

/**
 * Tests an address with {@code GET /api/health} before the app connects to it. Blocking, but bounded by the timeout:
 * run it off the JavaFX thread. It never throws; every outcome is a {@link ConnectionCheck}.
 */
public class ConnectionProbe {

    public static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(5);

    /** Sends one request; tests replace it to simulate failures that need no real server. */
    interface Exchange {
        HttpResponse<String> send(HttpRequest request) throws IOException, InterruptedException;
    }

    private final Duration timeout;
    private final Exchange exchange;

    public ConnectionProbe() {
        this(DEFAULT_TIMEOUT);
    }

    public ConnectionProbe(Duration timeout) {
        this.timeout = timeout;
        HttpClient http = HttpClient.newBuilder().connectTimeout(timeout).build();
        this.exchange = request -> http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    ConnectionProbe(Duration timeout, Exchange exchange) {
        this.timeout = timeout;
        this.exchange = exchange;
    }

    public ConnectionCheck check(String baseUrl) {
        HttpRequest request;
        try {
            String base = baseUrl.trim();
            while (base.endsWith("/")) {
                base = base.substring(0, base.length() - 1);
            }
            request = HttpRequest.newBuilder(URI.create(base + "/api/health"))
                    .timeout(timeout).header("Accept", "application/json").GET().build();
        } catch (RuntimeException e) {
            return ConnectionCheck.CANNOT_REACH;
        }
        try {
            HttpResponse<String> response = exchange.send(request);
            return classify(response.statusCode(), response.body());
        } catch (IOException e) {
            return classify(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return ConnectionCheck.CANNOT_REACH;
        } catch (RuntimeException e) {
            return ConnectionCheck.CANNOT_REACH;
        }
    }

    /** A certificate problem anywhere in the cause chain; everything else that fails on the wire is unreachable. */
    static ConnectionCheck classify(Throwable error) {
        for (Throwable t = error; t != null; t = t.getCause()) {
            if (t instanceof SSLHandshakeException) {
                return ConnectionCheck.CERTIFICATE;
            }
            if (t.getCause() == t) {
                break;
            }
        }
        return ConnectionCheck.CANNOT_REACH;
    }

    /** JuryFlow answers a JSON object whose "status" is UP, or DOWN (503) when its database is missing. */
    static ConnectionCheck classify(int status, String body) {
        if (body == null || body.isBlank()) {
            return ConnectionCheck.NOT_JURYFLOW;
        }
        JsonNode node;
        try {
            node = Json.mapper().readTree(body);
        } catch (JsonProcessingException e) {
            return ConnectionCheck.NOT_JURYFLOW;
        }
        if (node == null || !node.isObject() || !node.path("status").isTextual()) {
            return ConnectionCheck.NOT_JURYFLOW;
        }
        String state = node.path("status").asText();
        if (state.equals("UP") && status >= 200 && status < 300) {
            return ConnectionCheck.CONNECTED;
        }
        if (state.equals("DOWN") && (status == 503 || (status >= 200 && status < 300))) {
            return ConnectionCheck.DATABASE_DOWN;
        }
        return ConnectionCheck.NOT_JURYFLOW;
    }
}
