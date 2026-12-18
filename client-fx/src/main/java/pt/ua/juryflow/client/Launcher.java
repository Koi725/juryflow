package pt.ua.juryflow.client;

import javafx.application.Application;

/** Main class. It does not extend Application, so the app also starts from a plain class path. */
public final class Launcher {

    private Launcher() {
    }

    public static void main(String[] args) {
        Application.launch(JuryFlowApp.class, args);
    }
}
