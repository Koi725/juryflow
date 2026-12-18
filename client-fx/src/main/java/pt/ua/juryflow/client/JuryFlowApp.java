package pt.ua.juryflow.client;

import java.time.Duration;
import java.util.List;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import pt.ua.juryflow.client.common.AppContext;
import pt.ua.juryflow.client.common.AppServices;
import pt.ua.juryflow.client.common.api.ApiClient;
import pt.ua.juryflow.client.common.session.Session;
import pt.ua.juryflow.client.common.ui.Navigator;

/** The JavaFX application: builds the services, the window and opens the sign-in view. */
public class JuryFlowApp extends Application {

    public static final String THEME = "/pt/ua/juryflow/client/css/theme.css";
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(30);

    @Override
    public void start(Stage stage) {
        String serverUrl = serverUrl(getParameters().getRaw());
        Scene scene = createScene();
        AppContext context = createContext(scene, serverUrl);
        stage.setTitle("JuryFlow");
        stage.getIcons().add(new Image(JuryFlowApp.class.getResourceAsStream("/pt/ua/juryflow/client/img/icon.png")));
        stage.setMinWidth(1100);
        stage.setMinHeight(700);
        stage.setScene(scene);
        context.navigator().showLogin(null);
        stage.show();
    }

    /** One scene for the whole app with the theme; the navigator swaps its root. */
    public static Scene createScene() {
        Scene scene = new Scene(new StackPane(), 1440, 900);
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

    /** {@code --server=<url>} or the JURYFLOW_SERVER variable; the config file comes with standalone mode. */
    private static String serverUrl(List<String> args) {
        for (String arg : args) {
            if (arg.startsWith("--server=")) {
                return arg.substring("--server=".length());
            }
        }
        String env = System.getenv("JURYFLOW_SERVER");
        return env == null || env.isBlank() ? "http://localhost:8080" : env;
    }
}
