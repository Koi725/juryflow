package pt.ua.juryflow.client;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.stage.Stage;
import pt.ua.juryflow.client.common.AppContext;
import pt.ua.juryflow.client.common.AppServices;
import pt.ua.juryflow.client.common.api.ApiClient;
import pt.ua.juryflow.client.common.config.AppConfig;
import pt.ua.juryflow.client.common.config.ConfigLoader;
import pt.ua.juryflow.client.common.session.Session;
import pt.ua.juryflow.client.common.ui.Navigator;
import pt.ua.juryflow.client.common.ui.StartupView;
import pt.ua.juryflow.client.common.ui.TaskRunner;
import pt.ua.juryflow.client.diagnostics.GuiCheck;
import pt.ua.juryflow.client.diagnostics.GuiCheckOptions;
import pt.ua.juryflow.client.local.StartupCoordinator;

/**
 * The JavaFX application. Reads juryflow.properties; in local mode starts the bundled server and waits for it,
 * then opens the sign-in view. The local server is stopped when the window closes.
 */
public class JuryFlowApp extends Application {

    public static final String THEME = "/pt/ua/juryflow/client/css/theme.css";
    /** The smallest window every screen is laid out for (content scrolls below this). */
    public static final double MIN_WIDTH = 1024;
    public static final double MIN_HEIGHT = 700;
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(30);

    @Override
    public void start(Stage stage) {
        Scene scene = createScene();
        StartupView startup = new StartupView();
        scene.setRoot(startup);
        stage.setTitle("JuryFlow");
        stage.getIcons().add(new Image(JuryFlowApp.class.getResourceAsStream("/pt/ua/juryflow/client/img/icon.png")));
        applyWindowLimits(stage);
        stage.setScene(scene);
        stage.show();
        connect(stage, scene, startup, getParameters().getRaw().toArray(String[]::new));
    }

    @Override
    public void stop() {
        StartupCoordinator.shutdown();
    }

    /** Loads the configuration and prepares the server off the JavaFX thread. */
    private void connect(Stage stage, Scene scene, StartupView startup, String[] args) {
        Optional<GuiCheckOptions> guiCheck = GuiCheckOptions.parse(List.of(args), System.getenv());
        Task<String> task = new Task<>() {
            @Override
            protected String call() {
                AppConfig config = ConfigLoader.forThisProcess().load(args);
                return StartupCoordinator.prepare(config, message -> Platform.runLater(() -> startup.progress(message)));
            }
        };
        task.setOnSucceeded(event -> {
            createContext(scene, task.getValue()).navigator().showLogin(null);
            guiCheck.ifPresent(options -> GuiCheck.start(options, stage));
        });
        task.setOnFailed(event -> startup.failed(task.getException().getMessage(),
                () -> connect(stage, scene, startup, args), Platform::exit));
        TaskRunner.submit(task);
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
        AppServices services = new AppServices(new ApiClient(serverUrl, REQUEST_TIMEOUT));
        Navigator navigator = new Navigator(scene);
        AppContext context = new AppContext(services, new Session(), navigator);
        navigator.init(context);
        return context;
    }
}
