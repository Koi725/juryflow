package pt.ua.juryflow.client.auth.model;

import java.util.LinkedHashMap;
import java.util.Map;

/** Checks of the password change form, the same rules as the server (8-72 characters, different, confirmed). */
public final class PasswordRules {

    public static final int MIN = 8;
    public static final int MAX = 72;

    private PasswordRules() {
    }

    /** Field name to message; empty when the form is valid. */
    public static Map<String, String> validate(String current, String next, String confirmation) {
        Map<String, String> errors = new LinkedHashMap<>();
        if (current == null || current.isEmpty()) {
            errors.put("currentPassword", "Enter your current password.");
        }
        if (next == null || next.length() < MIN || next.length() > MAX) {
            errors.put("newPassword", "Use " + MIN + " to " + MAX + " characters.");
        } else if (next.equals(current)) {
            errors.put("newPassword", "Choose a password different from the current one.");
        }
        if (next != null && !next.equals(confirmation)) {
            errors.put("confirmation", "The two passwords do not match.");
        }
        return errors;
    }
}
