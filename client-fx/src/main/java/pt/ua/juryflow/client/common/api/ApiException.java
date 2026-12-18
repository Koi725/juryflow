package pt.ua.juryflow.client.common.api;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** An error answered by the server (with its {@code code}), or a network failure (status 0). */
public class ApiException extends RuntimeException {

    public static final int NETWORK = 0;

    private final int status;
    private final String code;
    private final Map<String, String> fieldErrors;
    private final Integer retryAfterSeconds;

    public ApiException(int status, String code, String message, Map<String, String> fieldErrors, Integer retryAfterSeconds) {
        super(message);
        this.status = status;
        this.code = code;
        this.fieldErrors = Collections.unmodifiableMap(new LinkedHashMap<>(fieldErrors == null ? Map.of() : fieldErrors));
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public static ApiException network(String message, Throwable cause) {
        ApiException error = new ApiException(NETWORK, "NETWORK", message, Map.of(), null);
        error.initCause(cause);
        return error;
    }

    public int status() {
        return status;
    }

    /** The server's error code ({@code VALIDATION_FAILED}, {@code ILLEGAL_TRANSITION}...), or {@code NETWORK}. */
    public String code() {
        return code;
    }

    /** Field name to message; only filled for {@code VALIDATION_FAILED}. */
    public Map<String, String> fieldErrors() {
        return fieldErrors;
    }

    /** Seconds from {@code Retry-After} on a 429, otherwise null. */
    public Integer retryAfterSeconds() {
        return retryAfterSeconds;
    }

    public boolean isNetwork() {
        return status == NETWORK;
    }

    public boolean isUnauthorized() {
        return status == 401;
    }

    public boolean isPasswordChangeRequired() {
        return status == 403 && "PASSWORD_CHANGE_REQUIRED".equals(code);
    }

    public boolean isTooManyAttempts() {
        return status == 429;
    }

    public boolean hasCode(String expected) {
        return expected.equals(code);
    }
}
