package pt.ua.juryflow.client;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.stage.Stage;
import pt.ua.juryflow.client.auth.ConnectController;
import pt.ua.juryflow.client.auth.ConnectionTexts;
import pt.ua.juryflow.client.common.AppContext;
import pt.ua.juryflow.client.common.AppServices;
import pt.ua.juryflow.client.common.api.ApiClient;
import pt.ua.juryflow.client.common.api.ConnectionProbe;
import pt.ua.juryflow.client.common.config.AppConfig;
import pt.ua.juryflow.client.common.config.ConfigLoader;
import pt.ua.juryflow.client.common.config.ConnectionChoice;
import pt.ua.juryflow.client.common.config.ConnectionStore;
import pt.ua.juryflow.client.common.session.Session;
import pt.ua.juryflow.client.common.ui.Navigator;
import pt.ua.juryflow.client.common.ui.StartupView;
import pt.ua.juryflow.client.common.ui.TaskRunner;
import pt.ua.juryflow.client.diagnostics.GuiCheck;
import pt.ua.juryflow.client.diagnostics.GuiCheckOptions;
import pt.ua.juryflow.client.local.StartupCoordinator;
import pt.ua.juryflow.client.local.StartupProblem;

/**
 * The JavaFX application. With no saved connection it first shows the connect view; then it reads juryflow.properties,
 * in local mode starts the bundled server and waits for it, and opens the sign-in view. The local server is stopped
 * when the window closes and when the connection is changed.
 */
public class JuryFlowApp extends Application {

    public static final String THEME = "/pt/ua/juryflow/client/css/theme.css";
    /** The smallest window every screen is laid out for (content scrolls below this). */
    public static final double MIN_WIDTH = 1024;
    public static final double MIN_HEIGHT = 700;
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(30);

    private static Runnable serverStopper = StartupCoordinator::shutdown;

    @Override
    public void start(Stage stage) {
        Scene scene = createScene();
        scene.setRoot(new StartupView());
        stage.setTitle("JuryFlow");
        stage.getIcons().add(new Image(JuryFlowApp.class.getResourceAsStream("/pt/ua/juryflow/client/img/icon.png")));
        applyWindowLimits(stage);
        stage.setScene(scene);
        stage.show();
        String[] args = getParameters().getRaw().toArray(String[]::new);
        Optional<GuiCheckOptions> guiCheck = GuiCheckOptions.parse(List.of(args), System.getenv());
        // A named config file or a GUI check is a scripted start: it never asks.
        if (!isScripted(args, guiCheck) && ConnectionStore.forThisProcess().load().isEmpty()) {
            showConnect(stage, scene, args, guiCheck, null);
        } else {
            connect(stage, scene, args, guiCheck);
        }
    }

    @Override
    public void stop() {
        serverStopper.run();
    }

    /** Tests only: what {@link #stop()} calls to stop the local server. */
    public static void useServerStopper(Runnable stopper) {
        serverStopper = stopper == null ? StartupCoordinator::shutdown : stopper;
    }

    private static boolean isScripted(String[] args, Optional<GuiCheckOptions> guiCheck) {
        if (guiCheck.isPresent()) {
            return true;
        }
        for (String arg : args) {
            if (arg.startsWith("--config=")) {
                return true;
            }
        }
        String fromEnv = System.getenv("JURYFLOW_CONFIG");
        return fromEnv != null && !fromEnv.isBlank();
    }

    /** The server is ready: its address and where it is, in words for the sign-in screen. */
    private record Prepared(String url, String target) {
    }

    /** Loads the configuration and prepares the server off the JavaFX thread. */
    private void connect(Stage stage, Scene scene, String[] args, Optional<GuiCheckOptions> guiCheck) {
        StartupView startup = new StartupView();
        scene.setRoot(startup);
        Task<Prepared> task = new Task<>() {
            @Override
            protected Prepared call() {
                AppConfig config = ConfigLoader.forThisProcess().load(args);
                String url = StartupCoordinator.prepare(config, message -> Platform.runLater(() -> startup.progress(message)));
                return new Prepared(url, config.isLocal() ? ConnectionTexts.THIS_COMPUTER : url);
            }
        };
        task.setOnSucceeded(event -> {
            Prepared ready = task.getValue();
            createContext(scene, ready.url(), ready.target(), () -> changeConnection(stage, scene, args, guiCheck))
                    .navigator().showLogin(null);
            guiCheck.ifPresent(options -> GuiCheck.start(options, stage));
        });
        task.setOnFailed(event -> startup.failed(StartupProblem.from(task.getException()),
                () -> connect(stage, scene, args, guiCheck),
                () -> changeConnection(stage, scene, args, guiCheck)));
        TaskRunner.submit(task);
    }

    /** Stops a local server this app started, then asks again where to connect. */
    private void changeConnection(Stage stage, Scene scene, String[] args, Optional<GuiCheckOptions> guiCheck) {
        TaskRunner.submit(() -> {
            serverStopper.run();
            Platform.runLater(() -> showConnect(stage, scene, args, guiCheck,
                    ConnectionStore.forThisProcess().load().orElse(null)));
        });
    }

    private void showConnect(Stage stage, Scene scene, String[] args, Optional<GuiCheckOptions> guiCheck,
                             ConnectionChoice current) {
        FXMLLoader loader = new FXMLLoader(JuryFlowApp.class.getResource(ConnectController.VIEW));
        Parent root;
        try {
            root = loader.load();
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot load " + ConnectController.VIEW, e);
        }
        ConnectController controller = loader.getController();
        controller.init(ConnectionStore.forThisProcess(), new ConnectionProbe(), current,
                choice -> connect(stage, scene, args, guiCheck));
        scene.setRoot(root);
    }

    /** The window never shrinks below the size the screens are laid out for. */
    public static void applyWindowLimits(Stage stage) {
        stage.setMinWidth(MIN_WIDTH);
        stage.setMinHeight(MIN_HEIGHT);
    }

    /** One scene for the whole app with the theme; the navigator swaps its root. */
    public static Scene createScene() {
        Scene scene = new Scene(new javafx.scene.layout.StackPane(), 1440, 900);
        scene.getStylesheets().add(JuryFlowApp.class.getResource(THEME).toExternalForm());
        return scene;
    }

    public static AppContext createContext(Scene scene, String serverUrl) {
        return createContext(scene, serverUrl, null, null);
    }

    /**
     * Like {@link #createContext(Scene, String)}; {@code target} is shown on the sign-in screen (null: the address)
     * and {@code changeConnection} is what its "Connection settings" link runs (null: no link).
     */
    public static AppContext createContext(Scene scene, String serverUrl, String target, Runnable changeConnection) {
        AppServices services = new AppServices(new ApiClient(serverUrl, REQUEST_TIMEOUT));
        Navigator navigator = new Navigator(scene);
        AppContext context = new AppContext(services, new Session(), navigator, target, changeConnection);
        navigator.init(context);
        return context;
    }
}
