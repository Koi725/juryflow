package pt.ua.juryflow.user.dto;

/** Field formats shared by the manual registration form and the Excel import. */
public final class UserRules {

    public static final String USERNAME_REGEX = "[A-Za-z0-9._-]+";
    public static final String USERNAME_MESSAGE = "may only contain letters, digits, '.', '_' and '-'";
    public static final String STUDENT_NUMBER_REGEX = "[A-Za-z0-9]+";
    public static final String STUDENT_NUMBER_MESSAGE = "may only contain letters and digits";

    private UserRules() {
    }
}
