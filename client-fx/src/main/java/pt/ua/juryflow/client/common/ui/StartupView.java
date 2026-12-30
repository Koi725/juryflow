package pt.ua.juryflow.client.common.ui;

import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import pt.ua.juryflow.client.local.StartupProblem;

/** Shown while the app reads its configuration and, in local mode, starts the bundled server. */
public class StartupView extends StackPane {

    private final Label status = new Label("Reading the configuration");
    private final ProgressIndicator spinner = new ProgressIndicator();
    private final Label problem = new Label();
    private final HBox actions = new HBox(10);
    private final VBox card = new VBox(14);

    public StartupView() {
        getStyleClass().add("password-page");
        setId("startup");
        ImageView logo = new ImageView(new Image(StartupView.class.getResourceAsStream("/pt/ua/juryflow/client/img/icon.png")));
        logo.setFitWidth(48);
        logo.setFitHeight(48);
        Label title = new Label("Starting JuryFlow");
        title.getStyleClass().add("page-title");
        status.getStyleClass().add("muted");
        status.setWrapText(true);
        spinner.setMaxSize(40, 40);
        problem.setWrapText(true);
        problem.getStyleClass().add("field-error");
        problem.setId("startup-problem");
        hide(problem);
        hide(actions);
        card.getStyleClass().add("auth-card");
        card.setAlignment(Pos.CENTER_LEFT);
        card.setMaxHeight(USE_PREF_SIZE);
        card.getChildren().addAll(logo, title, status, spinner, problem, actions);
        getChildren().add(card);
    }

    public void progress(String message) {
        status.setText(message);
    }

    /** Shows why the start failed, with Try again and Quit. */
    public void failed(String message, Runnable retry, Runnable quit) {
        status.setText("JuryFlow could not start.");
        hide(spinner);
        problem.setText(message);
        show(problem);
        Button again = new Button("Try again");
        again.getStyleClass().add("button-primary");
        again.setDefaultButton(true);
        again.setOnAction(e -> {
            hide(problem);
            hide(actions);
            show(spinner);
            retry.run();
        });
        Button close = new Button("Quit");
        close.setOnAction(e -> quit.run());
        actions.getChildren().setAll(again, close);
        show(actions);
    }

    /** Shows a plain problem: what happened, what to do, Retry and Change connection. */
    public void failed(StartupProblem problemInfo, Runnable retry, Runnable changeConnection) {
        status.setText(problemInfo.title());
        hide(spinner);
        problem.setText(problemInfo.advice());
        show(problem);
        Button again = new Button("Retry");
        again.setId("startup-retry");
        again.getStyleClass().add("button-primary");
        again.setDefaultButton(true);
        again.setOnAction(e -> {
            hide(problem);
            hide(actions);
            show(spinner);
            retry.run();
        });
        Button change = new Button("Change connection");
        change.setId("startup-change");
        change.setOnAction(e -> changeConnection.run());
        actions.getChildren().setAll(again, change);
        show(actions);
    }

    private static void show(javafx.scene.Node node) {
        node.setVisible(true);
        node.setManaged(true);
    }

    private static void hide(javafx.scene.Node node) {
        node.setVisible(false);
        node.setManaged(false);
    }
}
