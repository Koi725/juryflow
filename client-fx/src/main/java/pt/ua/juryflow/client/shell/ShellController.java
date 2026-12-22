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
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import pt.ua.juryflow.client.common.model.HealthResponse;
import pt.ua.juryflow.client.common.model.UserResponse;
import pt.ua.juryflow.client.common.ui.BaseController;
import pt.ua.juryflow.client.common.ui.Screen;
import pt.ua.juryflow.client.common.ui.ScreenFrame;
import pt.ua.juryflow.client.help.HelpPanel;

/**
 * The frame around every screen: menu by role, top bar with Back, the breadcrumb and the server connection,
 * the help panel (F1). Back: Cmd/Ctrl+[ or Alt+Left; Forward: Cmd/Ctrl+] or Alt+Right.
 */
public class ShellController extends BaseController {

    private static final String SHORTCUT_KEY = ShellController.class.getName() + ".shortcuts";
    private static final Duration HEALTH_PERIOD = Duration.seconds(30);
    private static final KeyCombination BACK_SHORTCUT = new KeyCodeCombination(KeyCode.OPEN_BRACKET, KeyCombination.SHORTCUT_DOWN);
    private static final KeyCombination BACK_ALT = new KeyCodeCombination(KeyCode.LEFT, KeyCombination.ALT_DOWN);
    private static final KeyCombination FORWARD_SHORTCUT = new KeyCodeCombination(KeyCode.CLOSE_BRACKET, KeyCombination.SHORTCUT_DOWN);
    private static final KeyCombination FORWARD_ALT = new KeyCodeCombination(KeyCode.RIGHT, KeyCombination.ALT_DOWN);

    @FXML
    private VBox menu;
    @FXML
    private Label userName;
    @FXML
    private Label userRole;
    @FXML
    private Button backButton;
    @FXML
    private HBox breadcrumb;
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
        backButton.setOnAction(e -> app.navigator().back());
        showBack(false);
        content.sceneProperty().addListener((obs, old, scene) -> installShortcuts(scene));
        installShortcuts(content.getScene());
        startHealthChecks();
    }

    /** Puts a loaded screen in the content area, marks it in the menu and updates Back and the breadcrumb. */
    public void showScreen(Screen screen, Object param, ScreenFrame view) {
        shown = screen;
        content.getChildren().setAll(view);
        boolean detail = screen.isDetail(param);
        buildBreadcrumb(screen, detail);
        ToggleButton item = menuItems.get(screen);
        if (item == null && screen.parent() != null) {
            item = menuItems.get(screen.parent());
        }
        // A screen with no menu entry and no parent in the menu (Change password) leaves nothing selected.
        menuGroup.selectToggle(item);
        showBack(app.navigator().canGoBack());
        if (detail) {
            addBackToList(view, screen.parent());
        }
        helpPanel.show(screen);
    }

    private void showBack(boolean visible) {
        backButton.setVisible(visible);
        backButton.setManaged(visible);
    }

    /** Group (a link to its first list page) / [parent list] / current page (plain text). */
    private void buildBreadcrumb(Screen screen, boolean detail) {
        breadcrumb.getChildren().clear();
        String group = screen.breadcrumbGroup();
        Screen groupHome = groupHome(group);
        breadcrumb.getChildren().add(groupHome == null ? crumbText(group) : crumbLink(group, groupHome, "crumb-group"));
        String title = screen.title();
        if (detail) {
            Screen parent = screen.parent();
            breadcrumb.getChildren().addAll(separator(), crumbLink(parent.listName(), parent, "crumb-parent"));
            // A list and its detail page can share a title ("Defence minutes"): do not repeat it.
            if (parent.listName().equals(title)) {
                title = "Details";
            }
        }
        Label current = crumbText(title);
        current.getStyleClass().add("crumb-current");
        breadcrumb.getChildren().addAll(separator(), current);
    }

    /** The first menu screen of a group the person may open, or null. */
    private Screen groupHome(String group) {
        return menuItems.keySet().stream().filter(s -> s.menuGroup().equals(group)).findFirst().orElse(null);
    }

    private Hyperlink crumbLink(String text, Screen target, String id) {
        Hyperlink link = new Hyperlink(text);
        link.setId(id);
        link.getStyleClass().add("crumb-link");
        link.setOnAction(e -> app.navigator().go(target, null));
        return link;
    }

    private static Label crumbText(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("crumb");
        return label;
    }

    private static Label separator() {
        Label label = new Label("/");
        label.getStyleClass().add("crumb-separator");
        return label;
    }

    /** "← Back to <list>" at the top of the page header of a detail page. */
    private void addBackToList(ScreenFrame view, Screen parent) {
        Hyperlink link = new Hyperlink("\u2190 Back to " + parent.listName());
        link.setId("backToList");
        link.getStyleClass().add("back-to-list");
        link.setOnAction(e -> app.navigator().go(parent, null));
        Node page = view.getChildren().get(0);
        if (page instanceof ScrollPane scroll) {
            page = scroll.getContent();
        }
        Node header = page == null ? null : page.lookup(".page-header");
        if (header instanceof Pane pane) {
            pane.getChildren().add(0, link);
        } else if (page instanceof Pane pane) {
            pane.getChildren().add(0, link);
        }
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
            } else if (BACK_SHORTCUT.match(event) || BACK_ALT.match(event) && !inTextField(scene)) {
                app.navigator().back();
                event.consume();
            } else if (FORWARD_SHORTCUT.match(event) || FORWARD_ALT.match(event) && !inTextField(scene)) {
                app.navigator().forward();
                event.consume();
            }
        };
        scene.addEventFilter(KeyEvent.KEY_PRESSED, filter);
        scene.getProperties().put(SHORTCUT_KEY, filter);
    }

    /** Alt+Left/Right move by word in text fields on macOS: leave them to the field. */
    private static boolean inTextField(Scene scene) {
        return scene.getFocusOwner() instanceof TextInputControl;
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
