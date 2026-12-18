package pt.ua.juryflow.client.project.model;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Client-side checks that mirror the server rules; each returns field name to message (empty when valid). */
public final class ProposalValidation {

    public static final int THEME_MIN = 5;
    public static final int THEME_MAX = 120;
    public static final int SUMMARY_MIN = 30;
    public static final int SUMMARY_MAX = 1500;
    public static final int GROUP_MIN = 2;
    public static final int GROUP_MAX = 5;
    public static final int COMMENT_MIN = 5;
    public static final int COMMENT_MAX = 1000;

    private ProposalValidation() {
    }

    /** memberIds must include the author. */
    public static Map<String, String> validateProposal(String theme, String summary, List<Long> memberIds) {
        Map<String, String> errors = new LinkedHashMap<>();
        int themeLength = theme == null ? 0 : theme.trim().length();
        int summaryLength = summary == null ? 0 : summary.trim().length();
        if (themeLength < THEME_MIN || themeLength > THEME_MAX) {
            errors.put("theme", "Theme must have " + THEME_MIN + " to " + THEME_MAX + " characters");
        }
        if (summaryLength < SUMMARY_MIN || summaryLength > SUMMARY_MAX) {
            errors.put("summary", "Summary must have " + SUMMARY_MIN + " to " + SUMMARY_MAX + " characters");
        }
        List<Long> ids = memberIds == null ? List.of() : memberIds;
        if (new HashSet<>(ids).size() != ids.size()) {
            errors.put("members", "A student appears twice in the group");
        } else if (ids.size() < GROUP_MIN || ids.size() > GROUP_MAX) {
            errors.put("members", "A group has " + GROUP_MIN + " to " + GROUP_MAX + " students");
        }
        return errors;
    }

    public static Map<String, String> validateDecision(DecisionKind decision, String comment, Long supervisorId) {
        Map<String, String> errors = new LinkedHashMap<>();
        int length = comment == null ? 0 : comment.trim().length();
        if (decision == DecisionKind.APPROVE) {
            if (supervisorId == null) {
                errors.put("supervisorId", "Choose the supervisor");
            }
            if (length > COMMENT_MAX) {
                errors.put("comment", "At most " + COMMENT_MAX + " characters");
            }
        } else if (length < COMMENT_MIN || length > COMMENT_MAX) {
            errors.put("comment", "Explain the decision in " + COMMENT_MIN + " to " + COMMENT_MAX + " characters");
        }
        return errors;
    }
}
