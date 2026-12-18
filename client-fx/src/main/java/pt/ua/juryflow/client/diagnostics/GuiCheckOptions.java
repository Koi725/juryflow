package pt.ua.juryflow.client.diagnostics;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Settings of the GUI check: the output folder from {@code --gui-check=<dir>} and the demo accounts from the environment. */
public record GuiCheckOptions(Path outputDir, String student, String professor, String password) {

    public static final String OPTION = "--gui-check=";
    public static final String ENV_STUDENT = "JURYFLOW_CHECK_STUDENT";
    public static final String ENV_PROFESSOR = "JURYFLOW_CHECK_PROFESSOR";
    public static final String ENV_PASSWORD = "JURYFLOW_CHECK_PASSWORD";
    public static final String DONE_FILE = "done.txt";

    /** The screenshots, in the order they are taken. */
    public static final List<String> SCREENSHOTS = List.of(
            "01-login.png", "02-student-dashboard.png", "03-project-detail.png",
            "04-professor-dashboard.png", "05-grading-sheet.png", "06-edition-comparison.png");

    /** Empty when the option is absent; throws when it is present but incomplete. */
    public static Optional<GuiCheckOptions> parse(List<String> args, Map<String, String> env) {
        String dir = null;
        for (String arg : args) {
            if (arg.startsWith(OPTION)) {
                dir = arg.substring(OPTION.length());
            }
        }
        if (dir == null) {
            return Optional.empty();
        }
        if (dir.isBlank()) {
            throw new IllegalArgumentException(OPTION + " needs a folder");
        }
        return Optional.of(new GuiCheckOptions(Path.of(dir), required(env, ENV_STUDENT), required(env, ENV_PROFESSOR),
                required(env, ENV_PASSWORD)));
    }

    private static String required(Map<String, String> env, String key) {
        String value = env.get(key);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("GUI check needs the environment variable " + key);
        }
        return value;
    }
}
