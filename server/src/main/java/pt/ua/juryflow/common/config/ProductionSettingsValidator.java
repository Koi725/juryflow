package pt.ua.juryflow.common.config;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;

/**
 * Fails startup when the "prod"/"production" profile runs together with "demo", or with a weak first-admin password.
 * The first-admin password is optional (it is only used to create the first account and should be removed after the
 * first start), but when it is set in production it must be strong. Login tokens are random values stored as
 * SHA-256 hashes, so there is no signing secret to check.
 * Plain class over an Environment so it can be tested without Spring; values are never put in the messages.
 */
public class ProductionSettingsValidator {

    static final String ADMIN_PASSWORD_KEY = "juryflow.bootstrap.admin.password";
    static final int MIN_ADMIN_PASSWORD_LENGTH = 12;

    private static final Set<String> WEAK_VALUES = Set.of(
            "changeme", "change-me", "changeit", "secret", "password", "passw0rd", "admin", "administrator",
            "default", "test", "demo", "juryflow", "letmein", "qwerty", "12345678", "123456789", "1234567890");

    private final Environment environment;

    public ProductionSettingsValidator(Environment environment) {
        this.environment = environment;
    }

    public boolean isProduction() {
        return environment.acceptsProfiles(Profiles.of("prod", "production"));
    }

    /** The problems found; empty when not in production or when everything is fine. */
    public List<String> problems() {
        List<String> problems = new ArrayList<>();
        if (!isProduction()) {
            return problems;
        }
        if (environment.acceptsProfiles(Profiles.of("demo"))) {
            problems.add("the 'demo' profile must not be active together with production");
        }
        String adminPassword = environment.getProperty(ADMIN_PASSWORD_KEY);
        if (adminPassword != null && !adminPassword.isBlank()) {
            check(problems, "ADMIN_PASSWORD (" + ADMIN_PASSWORD_KEY + ")", adminPassword, MIN_ADMIN_PASSWORD_LENGTH);
        }
        return problems;
    }

    public void validate() {
        List<String> problems = problems();
        if (!problems.isEmpty()) {
            throw new IllegalStateException(
                    "Unsafe production settings, refusing to start: " + String.join("; ", problems));
        }
    }

    private static void check(List<String> problems, String name, String value, int minLength) {
        if (value == null || value.isBlank()) {
            problems.add(name + " is missing");
        } else if (value.strip().length() < minLength) {
            problems.add(name + " is too short (at least " + minLength + " characters)");
        } else if (isWeak(value)) {
            problems.add(name + " is too weak (a common word or a repeated character)");
        }
    }

    private static boolean isWeak(String value) {
        String normal = value.strip().toLowerCase(Locale.ROOT);
        return WEAK_VALUES.contains(normal) || normal.chars().distinct().count() <= 2 || startsWithWeakWord(normal);
    }

    private static boolean startsWithWeakWord(String normal) {
        // "changemechangeme" or "password1234": a weak word padded to reach the length.
        String letters = normal.replaceAll("[^a-z]", "");
        return !letters.isEmpty() && WEAK_VALUES.stream()
                .filter(word -> word.chars().allMatch(Character::isLetter))
                .anyMatch(word -> letters.replace(word, "").isEmpty());
    }
}
