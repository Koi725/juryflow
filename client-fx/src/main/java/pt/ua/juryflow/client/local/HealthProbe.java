package pt.ua.juryflow.client.local;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** One GET /api/health call (no JavaFX, no Jackson). */
public final class HealthProbe {

    private static final Pattern VERSION = Pattern.compile("\"version\"\\s*:\\s*\"([^\"]*)\"");

    /** @param up HTTP 200 and status UP; @param version the server version, or null */
    public record Result(boolean up, int httpStatus, String version, String body) {
        public static Result unreachable(String reason) {
            return new Result(false, -1, null, reason);
        }
    }

    private HealthProbe() {
    }

    public static Result check(String baseUrl, Duration timeout) {
        try {
            HttpClient http = HttpClient.newBuilder().connectTimeout(timeout).build();
            HttpResponse<String> response = http.send(
                    HttpRequest.newBuilder(URI.create(baseUrl + "/api/health")).timeout(timeout).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            String body = response.body();
            boolean up = response.statusCode() == 200 && body.matches("(?s).*\"status\"\\s*:\\s*\"UP\".*");
            Matcher m = VERSION.matcher(body);
            return new Result(up, response.statusCode(), m.find() ? m.group(1) : null, body);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Result.unreachable("interrupted");
        } catch (Exception e) {
            return Result.unreachable(e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }
}
