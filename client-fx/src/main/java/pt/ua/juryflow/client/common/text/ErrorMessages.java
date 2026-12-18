package pt.ua.juryflow.client.common.text;

import com.fasterxml.jackson.core.type.TypeReference;
import java.util.Map;
import java.util.stream.Collectors;
import pt.ua.juryflow.client.common.api.ApiException;

/** Friendly texts for the server's error codes (docs/api.md). Codes not listed show the server's own message. */
public final class ErrorMessages {

    private static final Map<String, String> BY_CODE = TextResources.read("errors.json", new TypeReference<>() { });

    private ErrorMessages() {
    }

    public static String friendly(ApiException error) {
        if (error.isNetwork()) {
            return BY_CODE.get("NETWORK");
        }
        if (error.isTooManyAttempts()) {
            return tooManyAttempts(error.retryAfterSeconds());
        }
        if (!error.fieldErrors().isEmpty()) {
            return "Please check: " + error.fieldErrors().entrySet().stream()
                    .map(e -> e.getKey() + " " + e.getValue())
                    .collect(Collectors.joining("; ")) + ".";
        }
        String text = error.code() == null ? null : BY_CODE.get(error.code());
        return text != null ? text : error.getMessage();
    }

    public static String tooManyAttempts(Integer retryAfterSeconds) {
        if (retryAfterSeconds == null || retryAfterSeconds <= 0) {
            return "Too many failed sign-in attempts. Wait a moment and try again.";
        }
        if (retryAfterSeconds < 90) {
            return "Too many failed sign-in attempts. Try again in " + retryAfterSeconds + " seconds.";
        }
        return "Too many failed sign-in attempts. Try again in " + (int) Math.ceil(retryAfterSeconds / 60.0) + " minutes.";
    }
}
