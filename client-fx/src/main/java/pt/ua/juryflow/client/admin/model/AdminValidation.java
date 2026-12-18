package pt.ua.juryflow.client.admin.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import pt.ua.juryflow.client.common.model.MilestoneResponse;
import pt.ua.juryflow.client.common.model.MilestoneType;

/** Client-side checks of the administration forms (the server checks them again). Field name to message. */
public final class AdminValidation {

    public static final BigDecimal WEIGHT_TOTAL = new BigDecimal("100");
    public static final int COURSE_CODE_MAX = 32;
    public static final int NAME_MAX = 200;
    public static final int DESCRIPTION_MAX = 2000;
    public static final int MIN_PASSWORD_LENGTH = 8;
    public static final int MAX_PASSWORD_LENGTH = 72;

    private static final Pattern ACADEMIC_YEAR = Pattern.compile("^(\\d{4})/(\\d{4})$");
    private static final Pattern STUDENT_NUMBER = Pattern.compile("^[A-Za-z0-9]{1,32}$");
    private static final Pattern USERNAME = Pattern.compile("^[A-Za-z0-9._-]{3,64}$");
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private AdminValidation() {
    }

    public static boolean isValidEmail(String value) {
        String email = value == null ? "" : value.trim();
        return email.length() <= 255 && EMAIL.matcher(email).matches();
    }

    public static boolean isValidUsername(String value) {
        return value != null && USERNAME.matcher(value.trim()).matches();
    }

    public static boolean isValidStudentNumber(String value) {
        return value != null && STUDENT_NUMBER.matcher(value.trim()).matches();
    }

    /** "2025/2026": four digits, a slash, and the following year. Null when valid, else the message. */
    public static String academicYearError(String value) {
        Matcher match = ACADEMIC_YEAR.matcher(value == null ? "" : value.trim());
        if (!match.matches()) {
            return "Use the format 2027/2028";
        }
        if (Integer.parseInt(match.group(2)) != Integer.parseInt(match.group(1)) + 1) {
            return "The second year must follow the first";
        }
        return null;
    }

    public static Map<String, String> validateEdition(String academicYear, List<String> otherYearsOfCourse) {
        Map<String, String> errors = new LinkedHashMap<>();
        String error = academicYearError(academicYear);
        if (error != null) {
            errors.put("academicYear", error);
        } else if (otherYearsOfCourse.contains(academicYear.trim())) {
            errors.put("academicYear", "This course already has an edition for that year");
        }
        return errors;
    }

    public static Map<String, String> validateCourse(String code, String name, List<String> otherCodes) {
        Map<String, String> errors = new LinkedHashMap<>();
        String c = code == null ? "" : code.trim();
        String n = name == null ? "" : name.trim();
        if (c.isEmpty() || c.length() > COURSE_CODE_MAX) {
            errors.put("code", "Code is required (at most " + COURSE_CODE_MAX + " characters)");
        } else if (otherCodes.stream().anyMatch(o -> o.equalsIgnoreCase(c))) {
            errors.put("code", "Course code '" + c + "' already exists");
        }
        if (n.isEmpty() || n.length() > NAME_MAX) {
            errors.put("name", "Name is required (at most " + NAME_MAX + " characters)");
        }
        return errors;
    }

    /** {@code others}: the edition's other milestones (leave the edited one out). */
    public static Map<String, String> validateMilestone(String name, String description, Instant deadline,
                                                        MilestoneType type, List<MilestoneResponse> others) {
        Map<String, String> errors = new LinkedHashMap<>();
        String n = name == null ? "" : name.trim();
        if (n.length() < 2 || n.length() > 80) {
            errors.put("name", "Name must have 2 to 80 characters");
        } else if (others.stream().anyMatch(m -> m.name().equalsIgnoreCase(n))) {
            errors.put("name", "Another milestone has this name");
        }
        if (deadline == null) {
            errors.put("deadline", "Enter a valid deadline");
        }
        if (description != null && description.length() > DESCRIPTION_MAX) {
            errors.put("description", "At most " + DESCRIPTION_MAX + " characters");
        }
        if (type == MilestoneType.FINAL && others.stream().anyMatch(m -> m.type() == MilestoneType.FINAL)) {
            errors.put("type", "The edition already has a final submission");
        }
        return errors;
    }

    /** The sum of the weights, two decimals. */
    public static BigDecimal totalWeight(List<CriterionRequest> criteria) {
        return criteria.stream().map(c -> c.weight() == null ? BigDecimal.ZERO : c.weight())
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, java.math.RoundingMode.HALF_UP);
    }

    /** The set of criteria to save: names, weights above 0, a valid scale, and weights totalling exactly 100. */
    public static Map<String, String> validateCriteria(List<CriterionRequest> criteria) {
        Map<String, String> errors = new LinkedHashMap<>();
        if (criteria.isEmpty()) {
            errors.put("criteria", "Add at least one criterion");
        }
        for (int i = 0; i < criteria.size(); i++) {
            CriterionRequest c = criteria.get(i);
            String name = c.name() == null ? "" : c.name().trim();
            if (name.length() < 2) {
                errors.put("name-" + i, "Name is required");
            }
            if (c.weight() == null || c.weight().signum() <= 0 || c.weight().compareTo(WEIGHT_TOTAL) > 0
                    || c.weight().stripTrailingZeros().scale() > 2) {
                errors.put("weight-" + i, "Weight must be above 0 and at most 100 (two decimals)");
            }
            if (c.scaleMin() == null || c.scaleMax() == null || c.scaleMin().compareTo(c.scaleMax()) >= 0) {
                errors.put("scale-" + i, "The maximum must be greater than the minimum");
            }
        }
        for (int i = 0; i < criteria.size(); i++) {
            String name = criteria.get(i).name() == null ? "" : criteria.get(i).name().trim().toLowerCase(Locale.ROOT);
            for (int j = 0; j < i; j++) {
                String other = criteria.get(j).name() == null ? "" : criteria.get(j).name().trim().toLowerCase(Locale.ROOT);
                if (!name.isEmpty() && name.equals(other)) {
                    errors.put("name-" + i, "Duplicate criterion name");
                    break;
                }
            }
        }
        BigDecimal total = totalWeight(criteria);
        if (!criteria.isEmpty() && total.compareTo(WEIGHT_TOTAL) != 0) {
            errors.put("criteria", "Weights add up to " + total.stripTrailingZeros().toPlainString()
                    + ", they must add up to 100");
        }
        return errors;
    }

    public static Map<String, String> validateNewStudent(RegisterStudentRequest input, List<String> usernamesTaken,
                                                         List<String> numbersTaken) {
        Map<String, String> errors = new LinkedHashMap<>();
        if (!isValidStudentNumber(input.studentNumber())) {
            errors.put("studentNumber", "Up to 32 letters or digits");
        } else if (numbersTaken.contains(input.studentNumber().trim())) {
            errors.put("studentNumber", "Number already registered");
        }
        commonUserChecks(errors, input.fullName(), input.email(), input.username(), input.password(), usernamesTaken);
        return errors;
    }

    public static Map<String, String> validateNewProfessor(RegisterProfessorRequest input, List<String> usernamesTaken) {
        Map<String, String> errors = new LinkedHashMap<>();
        commonUserChecks(errors, input.fullName(), input.email(), input.username(), input.password(), usernamesTaken);
        return errors;
    }

    private static void commonUserChecks(Map<String, String> errors, String fullName, String email, String username,
                                         String password, List<String> usernamesTaken) {
        String name = fullName == null ? "" : fullName.trim();
        if (name.isEmpty() || name.length() > 200) {
            errors.put("fullName", "Full name is required (at most 200 characters)");
        }
        if (!isValidEmail(email)) {
            errors.put("email", "Enter a valid email address");
        }
        if (!isValidUsername(username)) {
            errors.put("username", "3 to 64 characters: letters, digits, . _ -");
        } else if (usernamesTaken.contains(username.trim())) {
            errors.put("username", "Username already taken");
        }
        if (password == null || password.length() < MIN_PASSWORD_LENGTH || password.length() > MAX_PASSWORD_LENGTH) {
            errors.put("password", MIN_PASSWORD_LENGTH + " to " + MAX_PASSWORD_LENGTH + " characters");
        }
    }
}
