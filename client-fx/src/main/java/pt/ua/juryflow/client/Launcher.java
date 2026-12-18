package pt.ua.juryflow.client;

import javafx.application.Application;
import pt.ua.juryflow.client.local.SmokeCheck;

/**
 * Main class. It does not extend Application, so the app also starts from a plain class path.
 * {@code --smoke} checks the configuration and the server without opening a window (used by the installer test).
 */
public final class Launcher {

    private Launcher() {
    }

    public static void main(String[] args) {
        for (String arg : args) {
            if ("--smoke".equals(arg)) {
                System.exit(SmokeCheck.run(args));
            }
        }
        Application.launch(JuryFlowApp.class, args);
    }
}
