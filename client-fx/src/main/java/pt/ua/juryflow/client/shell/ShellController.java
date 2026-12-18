package pt.ua.juryflow.client.shell;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javafx.concurrent.ScheduledService;
import javafx.concurrent.Task;
import javafx.event.EventHandler;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import pt.ua.juryflow.client.common.model.HealthResponse;
import pt.ua.juryflow.client.common.model.UserResponse;
import pt.ua.juryflow.client.common.ui.BaseController;
import pt.ua.juryflow.client.common.ui.Screen;
import pt.ua.juryflow.client.common.ui.ScreenFrame;
import pt.ua.juryflow.client.help.HelpPanel;

/** The frame around every screen: menu by role, top bar with the server connection, the help panel (F1). */
public class ShellController extends BaseController {

    private static final String SHORTCUT_KEY = ShellController.class.getName() + ".shortcuts";
    private static final Duration HEALTH_PERIOD = Duration.seconds(30);

    @FXML
    private VBox menu;
    @FXML
    private Label userName;
    @FXML
    private Label userRole;
    @FXML
    private Label breadcrumb;
    @FXML
    private Label connection;
    @FXML
    private Button helpButton;
    @FXML
    private StackPane content;
    @FXML
    private HelpPanel helpPanel;

    private final ToggleGroup menuGroup = new ToggleGroup();
    private final Map<Screen, ToggleButton> menuItems = new LinkedHashMap<>();
    private ScheduledService<HealthResponse> health;
    private Screen shown;

    @Override
    public void onShow(Object param) {
        UserResponse user = app.session().user();
        userName.setText(user.fullName());
        userRole.setText(roleLabel());
        buildMenu();
        setHelpVisible(false);
        helpButton.setOnAction(e -> setHelpVisible(!helpPanel.isVisible()));
        content.sceneProperty().addListener((obs, old, scene) -> installShortcuts(scene));
        installShortcuts(content.getScene());
        startHealthChecks();
    }

    /** Puts a loaded screen in the content area and marks it in the menu. */
    public void showScreen(Screen screen, ScreenFrame view) {
        shown = screen;
        content.getChildren().setAll(view);
        breadcrumb.setText(screen.menuGroup() == null ? screen.title() : screen.menuGroup() + "  /  " + screen.title());
        ToggleButton item = menuItems.get(screen);
        menuGroup.selectToggle(item);
        helpPanel.show(screen);
    }

    @FXML
    private void onChangePassword() {
        app.navigator().go(Screen.ACCOUNT, null);
    }

    @FXML
    private void onSignOut() {
        if (health != null) {
            health.cancel();
        }
        run(() -> {
            app.services().auth().logout();
            return null;
        }, ignored -> {
            app.session().end();
            app.navigator().showLogin("You signed out.");
        });
    }

    private void buildMenu() {
        menu.getChildren().clear();
        String group = null;
        for (Screen screen : Screen.values()) {
            if (!screen.inMenu() || !screen.audience().admits(app.session())) {
                continue;
            }
            if (!screen.menuGroup().equals(group)) {
                group = screen.menuGroup();
                Label heading = new Label(group.toUpperCase());
                heading.getStyleClass().add("menu-group");
                menu.getChildren().add(heading);
            }
            ToggleButton item = new ToggleButton(screen.title());
            item.getStyleClass().add("menu-item");
            item.setToggleGroup(menuGroup);
            item.setMaxWidth(Double.MAX_VALUE);
            item.setId("menu-" + screen.name().toLowerCase().replace('_', '-'));
            // Keep the current item selected when it is clicked again.
            item.setOnAction(e -> {
                item.setSelected(true);
                app.navigator().go(screen, null);
            });
            menuItems.put(screen, item);
            menu.getChildren().add(item);
        }
    }

    private String roleLabel() {
        if (app.session().isStudent()) {
            return "Student";
        }
        return app.session().isAdmin() ? "Professor · Administrator" : "Professor";
    }

    private void installShortcuts(Scene scene) {
        if (scene == null) {
            return;
        }
        // The scene outlives the shells: drop the filter of the previous shell so F1 toggles once.
        Object previous = scene.getProperties().remove(SHORTCUT_KEY);
        if (previous instanceof EventHandler<?> old) {
            @SuppressWarnings("unchecked")
            EventHandler<KeyEvent> handler = (EventHandler<KeyEvent>) old;
            scene.removeEventFilter(KeyEvent.KEY_PRESSED, handler);
        }
        EventHandler<KeyEvent> filter = event -> {
            if (event.getCode() == KeyCode.F1) {
                setHelpVisible(!helpPanel.isVisible());
                event.consume();
            } else if (event.getCode() == KeyCode.ESCAPE && helpPanel.isVisible()) {
                setHelpVisible(false);
                event.consume();
            }
        };
        scene.addEventFilter(KeyEvent.KEY_PRESSED, filter);
        scene.getProperties().put(SHORTCUT_KEY, filter);
    }

    private void setHelpVisible(boolean visible) {
        helpPanel.setVisible(visible);
        helpPanel.setManaged(visible);
        helpButton.getStyleClass().remove("active");
        if (visible) {
            helpButton.getStyleClass().add("active");
            if (shown != null) {
                helpPanel.show(shown);
            }
        }
    }

    /** Polls GET /api/health: every 30 s while up, backing off up to 2 minutes while down. */
    private void startHealthChecks() {
        health = new ScheduledService<>() {
            @Override
            protected Task<HealthResponse> createTask() {
                return new Task<>() {
                    @Override
                    protected HealthResponse call() {
                        HealthResponse answer = app.services().health().check();
                        if (!answer.isUp()) {
                            throw new IllegalStateException("database down");
                        }
                        return answer;
                    }
                };
            }
        };
        health.setPeriod(HEALTH_PERIOD);
        health.setRestartOnFailure(true);
        health.setBackoffStrategy(ScheduledService.EXPONENTIAL_BACKOFF_STRATEGY);
        health.setMaximumCumulativePeriod(Duration.minutes(2));
        health.setOnSucceeded(e -> setConnection(true));
        health.setOnFailed(e -> setConnection(false));
        health.lastValueProperty().addListener((obs, old, value) -> {
            if (value != null) {
                setConnection(true);
            }
        });
        connection.setText("Checking server");
        health.start();
    }

    private void setConnection(boolean up) {
        connection.setText(up ? "Server connected" : "Server unreachable - retrying");
        connection.getStyleClass().removeAll(List.of("connection-up", "connection-down"));
        connection.getStyleClass().add(up ? "connection-up" : "connection-down");
    }

    /** For tests: the menu entries shown to the signed-in person. */
    List<Node> menuEntries() {
        return menu.getChildren();
    }
}
