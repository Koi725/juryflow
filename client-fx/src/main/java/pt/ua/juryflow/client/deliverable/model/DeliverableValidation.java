package pt.ua.juryflow.client.deliverable.model;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Client-side checks that mirror the server rules; each returns field name to message (empty when valid). */
public final class DeliverableValidation {

    public static final long MAX_FILE_BYTES = 25L * 1024 * 1024;
    public static final List<String> ALLOWED_EXTENSIONS = List.of(".pdf", ".zip");
    public static final int NOTES_MAX = 500;
    public static final int COMMENT_MIN = 3;
    public static final int COMMENT_MAX = 1000;

    private DeliverableValidation() {
    }

    public static Map<String, String> validateSubmission(String fileName, long sizeBytes, String notes) {
        Map<String, String> errors = new LinkedHashMap<>();
        String name = fileName == null ? "" : fileName.trim().toLowerCase();
        if (name.isEmpty()) {
            errors.put("file", "Choose a file to submit");
        } else if (ALLOWED_EXTENSIONS.stream().noneMatch(name::endsWith)) {
            errors.put("file", "Only " + String.join(" or ", ALLOWED_EXTENSIONS) + " files are accepted");
        } else if (sizeBytes > MAX_FILE_BYTES) {
            errors.put("file", "The file is larger than 25 MB");
        } else if (sizeBytes <= 0) {
            errors.put("file", "The file is empty");
        }
        if (notes != null && notes.length() > NOTES_MAX) {
            errors.put("notes", "At most " + NOTES_MAX + " characters");
        }
        return errors;
    }

    public static Map<String, String> validateComment(String text) {
        int length = text == null ? 0 : text.trim().length();
        return length < COMMENT_MIN || length > COMMENT_MAX
                ? Map.of("comment", "Write " + COMMENT_MIN + " to " + COMMENT_MAX + " characters") : Map.of();
    }
}
