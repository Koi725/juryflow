package pt.ua.juryflow.client.common.api;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.ConnectException;
import java.net.URI;
import java.net.URLDecoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The only class that talks HTTP. Services call it; controllers never do.
 * Calls are blocking: run them off the JavaFX thread (see {@code BaseController.run}).
 * The token lives in memory only.
 */
public class ApiClient {

    private static final Pattern FILE_NAME_UTF8 = Pattern.compile("filename\\*=UTF-8''([^;]+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern FILE_NAME_PLAIN = Pattern.compile("filename=\"?([^\";]+)\"?", Pattern.CASE_INSENSITIVE);

    private final HttpClient http;
    private final String baseUrl;
    private final Duration timeout;
    private final ObjectMapper json = Json.mapper();
    private final List<Runnable> unauthorizedListeners = new CopyOnWriteArrayList<>();
    private final List<Runnable> passwordChangeListeners = new CopyOnWriteArrayList<>();
    private volatile String token;

    public ApiClient(String baseUrl, Duration timeout) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.timeout = timeout;
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    }

    public String baseUrl() {
        return baseUrl;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public boolean hasToken() {
        return token != null;
    }

    /** Runs after an authenticated call was answered 401 (the token is already cleared). */
    public void onUnauthorized(Runnable listener) {
        unauthorizedListeners.add(listener);
    }

    /** Runs when the server answers 403 PASSWORD_CHANGE_REQUIRED. */
    public void onPasswordChangeRequired(Runnable listener) {
        passwordChangeListeners.add(listener);
    }

    /** GET; a 204 No Content answers null. */
    public <T> T get(String path, Class<T> type) {
        return send("GET", path, null, null, typeOf(type), true);
    }

    public <T> T get(String path, TypeReference<T> type) {
        return send("GET", path, null, null, json.getTypeFactory().constructType(type), true);
    }

    public <T> List<T> getList(String path, Class<T> elementType) {
        return send("GET", path, null, null, json.getTypeFactory().constructCollectionType(List.class, elementType), true);
    }

    public <T> T post(String path, Object body, Class<T> type) {
        return send("POST", path, jsonBody(body), "application/json", typeOf(type), true);
    }

    public <T> T put(String path, Object body, Class<T> type) {
        return send("PUT", path, jsonBody(body), "application/json", typeOf(type), true);
    }

    public <T> List<T> postList(String path, Object body, Class<T> elementType) {
        return send("POST", path, jsonBody(body), "application/json",
                json.getTypeFactory().constructCollectionType(List.class, elementType), true);
    }

    /** POST without a session (login). */
    public <T> T postAnonymous(String path, Object body, Class<T> type) {
        return send("POST", path, jsonBody(body), "application/json", typeOf(type), false);
    }

    public <T> T postMultipart(String path, Multipart body, Class<T> type) {
        return send("POST", path, body.publisher(), body.contentType(), typeOf(type), true);
    }

    public void delete(String path) {
        send("DELETE", path, null, null, null, true);
    }

    /** Downloads a file; the name comes from Content-Disposition, otherwise {@code fallbackName}. */
    public DownloadedFile download(String path, String fallbackName) {
        HttpRequest request = request("GET", path, null, null, true).header("Accept", "*/*").build();
        HttpResponse<byte[]> response = execute(request, HttpResponse.BodyHandlers.ofByteArray());
        failIfNotOk(response.statusCode(), new String(response.body(), StandardCharsets.UTF_8),
                response.headers().firstValue("Retry-After").orElse(null), true);
        String name = fileNameFrom(response.headers().firstValue("Content-Disposition").orElse(null));
        String contentType = response.headers().firstValue("Content-Type").orElse("application/octet-stream");
        return new DownloadedFile(name == null ? fallbackName : name, contentType, response.body());
    }

    private <T> T send(String method, String path, HttpRequest.BodyPublisher body, String contentType, JavaType type,
                       boolean authenticated) {
        HttpRequest request = request(method, path, body, contentType, authenticated).build();
        HttpResponse<String> response = execute(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        boolean usedToken = authenticated && token != null;
        failIfNotOk(response.statusCode(), response.body(), response.headers().firstValue("Retry-After").orElse(null), usedToken);
        if (type == null || response.statusCode() == 204 || response.body() == null || response.body().isBlank()) {
            return null;
        }
        try {
            return json.readValue(response.body(), type);
        } catch (JsonProcessingException e) {
            throw new ApiException(response.statusCode(), "MALFORMED_RESPONSE", "The server answered something unexpected", Map.of(), null);
        }
    }

    private HttpRequest.Builder request(String method, String path, HttpRequest.BodyPublisher body, String contentType,
                                        boolean authenticated) {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .timeout(timeout)
                .header("Accept", "application/json")
                .method(method, body == null ? HttpRequest.BodyPublishers.noBody() : body);
        if (contentType != null) {
            builder.header("Content-Type", contentType);
        }
        String current = token;
        if (authenticated && current != null) {
            builder.header("Authorization", "Bearer " + current);
        }
        return builder;
    }

    private <B> HttpResponse<B> execute(HttpRequest request, HttpResponse.BodyHandler<B> handler) {
        try {
            return http.send(request, handler);
        } catch (HttpTimeoutException e) {
            throw ApiException.network("The server did not answer in time", e);
        } catch (ConnectException e) {
            throw ApiException.network("The server cannot be reached", e);
        } catch (IOException e) {
            throw ApiException.network("The server cannot be reached (" + e.getMessage() + ")", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw ApiException.network("The request was interrupted", e);
        }
    }

    private void failIfNotOk(int status, String body, String retryAfter, boolean usedToken) {
        if (status >= 200 && status < 300) {
            return;
        }
        ApiException error = mapError(status, body, retryAfter);
        if (status == 401 && usedToken) {
            token = null;
            unauthorizedListeners.forEach(Runnable::run);
        }
        if (error.isPasswordChangeRequired()) {
            passwordChangeListeners.forEach(Runnable::run);
        }
        throw error;
    }

    /** Turns the server's error body ({@code code}, {@code message}, {@code fieldErrors}) into an ApiException. */
    ApiException mapError(int status, String body, String retryAfter) {
        String code = null;
        String message = null;
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        try {
            JsonNode node = body == null || body.isBlank() ? null : json.readTree(body);
            if (node != null && node.isObject()) {
                code = text(node, "code");
                message = text(node, "message");
                for (JsonNode violation : node.path("fieldErrors")) {
                    fieldErrors.putIfAbsent(violation.path("field").asText(), violation.path("message").asText());
                }
            }
        } catch (JsonProcessingException ignored) {
            // Not JSON (for example a proxy page): fall back to the status.
        }
        if (message == null || message.isBlank()) {
            message = "The server answered with status " + status;
        }
        return new ApiException(status, code, message, fieldErrors, status == 429 ? seconds(retryAfter) : null);
    }

    static String fileNameFrom(String header) {
        if (header == null) {
            return null;
        }
        Matcher encoded = FILE_NAME_UTF8.matcher(header);
        if (encoded.find()) {
            return URLDecoder.decode(encoded.group(1), StandardCharsets.UTF_8);
        }
        Matcher plain = FILE_NAME_PLAIN.matcher(header);
        return plain.find() ? plain.group(1) : null;
    }

    private static Integer seconds(String retryAfter) {
        if (retryAfter == null) {
            return null;
        }
        try {
            double value = Double.parseDouble(retryAfter.trim());
            return value < 0 ? null : (int) Math.ceil(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : value.asText();
    }

    private HttpRequest.BodyPublisher jsonBody(Object body) {
        if (body == null) {
            return HttpRequest.BodyPublishers.noBody();
        }
        try {
            return HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body), StandardCharsets.UTF_8);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Cannot write the request body", e);
        }
    }

    private JavaType typeOf(Class<?> type) {
        return type == null || type == Void.class ? null : json.getTypeFactory().constructType(type);
    }
}
