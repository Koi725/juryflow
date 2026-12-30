package pt.ua.juryflow.client.common.ui;

import java.util.ArrayDeque;
import java.util.Deque;
import javafx.application.Platform;
import javafx.scene.Scene;
import pt.ua.juryflow.client.common.AppContext;
import pt.ua.juryflow.client.common.session.Session;
import pt.ua.juryflow.client.shell.ShellController;

/**
 * Moves between the sign-in view, the forced password change and the shell screens.
 * A screen the role may not open falls back to the person's dashboard.
 * Keeps a back/forward history of the shell screens; signing out clears it.
 */
public class Navigator {

    public static final String LOGIN_VIEW = "/pt/ua/juryflow/client/fxml/auth/login.fxml";
    public static final String PASSWORD_VIEW = "/pt/ua/juryflow/client/fxml/auth/change-password.fxml";
    public static final String SHELL_VIEW = "/pt/ua/juryflow/client/fxml/shell/shell.fxml";

    private final Scene scene;
    private ViewLoader loader;
    private Session session;
    private ShellController shell;
    private Screen current;
    private Entry shownEntry;
    private final Deque<Entry> backStack = new ArrayDeque<>();
    private final Deque<Entry> forwardStack = new ArrayDeque<>();

    /** One visited page: the screen and the parameter it was opened with. */
    public record Entry(Screen screen, Object param) {
    }

    public Navigator(Scene scene) {
        this.scene = scene;
    }

    /** Wires the navigator to the app (done once, after the context exists). */
    public void init(AppContext context) {
        this.loader = new ViewLoader(context);
        this.session = context.session();
        context.services().api().onUnauthorized(() -> Platform.runLater(() -> {
            if (session.isSignedIn()) {
                session.end();
                showLogin("Your session ended. Please sign in again.");
            }
        }));
        context.services().api().onPasswordChangeRequired(() -> Platform.runLater(this::showPasswordChange));
    }

    /** The sign-in view; {@code notice} is shown above the form (may be null). */
    public void showLogin(String notice) {
        shell = null;
        current = null;
        clearHistory();
        showFullWindow(LOGIN_VIEW, notice);
    }

    /** The forced password change: no menu until the password is changed. */
    public void showPasswordChange() {
        shell = null;
        current = null;
        clearHistory();
        showFullWindow(PASSWORD_VIEW, Boolean.TRUE);
    }

    public void goHome() {
        go(homeScreen(session), null);
    }

    /** The dashboard a person lands on: students, administrators and professors each have their own. */
    public static Screen homeScreen(Session who) {
        if (who.isStudent()) {
            return Screen.STUDENT_DASHBOARD;
        }
        return who.isAdmin() && viewExists(Screen.ADMIN_DASHBOARD) ? Screen.ADMIN_DASHBOARD : Screen.PROFESSOR_DASHBOARD;
    }

    private static boolean viewExists(Screen screen) {
        return Navigator.class.getResource(screen.fxml()) != null;
    }

    /** Opens a shell screen; {@code param} goes to the controller's onShow (often a project id). */
    public void go(Screen screen, Object param) {
        open(screen, param, true);
    }

    /** Opens the previous page of the history, if any. */
    public void back() {
        if (backStack.isEmpty() || !session.isSignedIn()) {
            return;
        }
        Entry target = backStack.pop();
        if (shownEntry != null) {
            forwardStack.push(shownEntry);
        }
        open(target.screen(), target.param(), false);
    }

    /** Opens the page left with {@link #back()}, if any. */
    public void forward() {
        if (forwardStack.isEmpty() || !session.isSignedIn()) {
            return;
        }
        Entry target = forwardStack.pop();
        if (shownEntry != null) {
            backStack.push(shownEntry);
        }
        open(target.screen(), target.param(), false);
    }

    public boolean canGoBack() {
        return !backStack.isEmpty();
    }

    public boolean canGoForward() {
        return !forwardStack.isEmpty();
    }

    /** The page shown before the current one, or null. */
    public Entry previous() {
        return backStack.peek();
    }

    private void clearHistory() {
        backStack.clear();
        forwardStack.clear();
        shownEntry = null;
    }

    private void open(Screen screen, Object param, boolean record) {
        if (!session.isSignedIn()) {
            showLogin(null);
            return;
        }
        Screen target = screen.audience().admits(session) ? screen : null;
        if (target == null) {
            goHome();
            return;
        }
        Entry entry = new Entry(target, param);
        if (record && shownEntry != null && !shownEntry.equals(entry)) {
            backStack.push(shownEntry);
            forwardStack.clear();
        }
        shownEntry = entry;
        if (shell == null) {
            ViewLoader.View view = loader.load(SHELL_VIEW, false);
            shell = (ShellController) view.controller();
            scene.setRoot(view.frame());
            shell.onShow(null);
        }
        ViewLoader.View view = loader.load(target.fxml(), true);
        current = target;
        shell.showScreen(target, param, view.frame());
        if (view.controller() != null) {
            view.controller().onShow(param);
        }
    }

    /** Opens the screen that is open now again (fresh data). */
    public void refresh(Object param) {
        if (current != null) {
            go(current, param);
        }
    }

    public Screen current() {
        return current;
    }

    private void showFullWindow(String fxml, Object param) {
        ViewLoader.View view = loader.load(fxml, false);
        scene.setRoot(view.frame());
        if (view.controller() != null) {
            view.controller().onShow(param);
        }
    }
}
