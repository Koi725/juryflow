package pt.ua.juryflow.client.support;

import java.nio.file.Path;
import javafx.scene.Scene;
import javafx.stage.Stage;
import pt.ua.juryflow.client.JuryFlowApp;
import pt.ua.juryflow.client.common.AppContext;
import pt.ua.juryflow.client.common.api.Json;
import pt.ua.juryflow.client.common.model.UserResponse;
import pt.ua.juryflow.client.common.ui.Screen;

/** Opens one real screen inside the real shell, signed in as an admin professor, against a stub server. */
public final class ScreenHarness {

    public static final String ADMIN = "{\"id\":5,\"username\":\"marta\",\"fullName\":\"Marta Silva\",\"email\":\"m@x.pt\","
            + "\"role\":\"PROFESSOR\",\"admin\":true,\"active\":true,\"studentNumber\":null,\"mustChangePassword\":false}";

    public Scene scene;
    public AppContext context;

    public static StubServer stub() {
        return new StubServer().on("GET", "/api/health", 200, "{\"status\":\"UP\",\"database\":\"UP\",\"version\":\"1.2.0\"}");
    }

    public void open(Stage stage, StubServer stub, Screen screen, Object param) {
        scene = JuryFlowApp.createScene();
        context = JuryFlowApp.createContext(scene, stub.baseUrl());
        try {
            context.session().start(Json.mapper().readValue(ADMIN, UserResponse.class));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        stage.setScene(scene);
        stage.show();
        context.navigator().go(screen, param);
    }

    public void snapshot(String name) {
        Snapshots.write(scene, Path.of("target", "snapshots", name + ".png"));
    }
}
