package pt.ua.juryflow.importer;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import pt.ua.juryflow.user.dto.UserRules;

/** Field-level checks for a spreadsheet row; mirrors the rules of the manual registration form. */
final class ImportRowValidator {

    private static final Pattern STUDENT_NUMBER = Pattern.compile(UserRules.STUDENT_NUMBER_REGEX);
    private static final Pattern USERNAME = Pattern.compile(UserRules.USERNAME_REGEX);
    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");

    private ImportRowValidator() {
    }

    /** Returns every problem found, empty when the row is valid. */
    static List<String> validate(ImportRow row) {
        List<String> problems = new ArrayList<>();
        if (row.studentNumber().isEmpty()) {
            problems.add("student_number is required");
        } else if (row.studentNumber().length() > 32 || !STUDENT_NUMBER.matcher(row.studentNumber()).matches()) {
            problems.add("student_number must be at most 32 letters or digits");
        }
        if (row.fullName().isEmpty()) {
            problems.add("full_name is required");
        } else if (row.fullName().length() > 200) {
            problems.add("full_name must be at most 200 characters");
        }
        if (row.email().isEmpty()) {
            problems.add("email is required");
        } else if (row.email().length() > 255 || !EMAIL.matcher(row.email()).matches()) {
            problems.add("email is not a valid address");
        }
        if (row.username().isEmpty()) {
            problems.add("username is required");
        } else if (row.username().length() < 3 || row.username().length() > 64
                || !USERNAME.matcher(row.username()).matches()) {
            problems.add("username must be 3 to 64 characters: letters, digits, '.', '_' or '-'");
        }
        return problems;
    }
}
