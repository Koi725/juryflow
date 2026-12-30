package pt.ua.juryflow.client.shell;

import static org.assertj.core.api.Assertions.assertThat;

import javafx.scene.Scene;
import javafx.scene.control.ToggleButton;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import org.testfx.util.WaitForAsyncUtils;
import pt.ua.juryflow.client.JuryFlowApp;
import pt.ua.juryflow.client.common.AppContext;
import pt.ua.juryflow.client.support.StubServer;

/** The administration group of the menu starts with the admin dashboard, for administrators only. */
@ExtendWith(ApplicationExtension.class)
class ShellAdminMenuTest {

    private static final String USER = "{\"id\":7,\"username\":\"%s\",\"fullName\":\"%s\",\"email\":\"x@x.pt\","
            + "\"role\":\"PROFESSOR\",\"admin\":%s,\"active\":true,\"studentNumber\":null,\"mustChangePassword\":false}";

    private final StubServer stub = new StubServer()
            .on("GET", "/api/health", 200, "{\"status\":\"UP\",\"database\":\"UP\",\"version\":\"1.2.1\"}");
    private AppContext context;

    @Start
    void start(Stage stage) {
        Scene scene = JuryFlowApp.createScene();
        context = JuryFlowApp.createContext(scene, stub.baseUrl());
        stage.setScene(scene);
        context.navigator().showLogin(null);
        stage.show();
    }

    @AfterEach
    void stop() {
        stub.close();
    }

    @Test
    void administratorSeesTheAdminDashboardFirstInAdministration(FxRobot robot) {
        signInAs(robot, "marta", "Marta Costa", true);
        ToggleButton item = robot.lookup("#menu-admin-dashboard").queryAs(ToggleButton.class);
        assertThat(item.getText()).isEqualTo("Dashboard");
        var entries = robot.lookup(".menu-item").queryAllAs(ToggleButton.class).stream().map(ToggleButton::getId).toList();
        assertThat(entries.indexOf("menu-admin-dashboard")).isLessThan(entries.indexOf("menu-edition-admin"));
    }

    @Test
    void professorWithoutAdminRightsDoesNotSeeIt(FxRobot robot) {
        signInAs(robot, "carlos", "Carlos Mendes", false);
        assertThat(robot.lookup("#menu-admin-dashboard").tryQuery()).isEmpty();
        assertThat(robot.lookup("#menu-professor-dashboard").tryQuery()).isPresent();
    }

    private void signInAs(FxRobot robot, String username, String fullName, boolean admin) {
        stub.on("POST", "/api/auth/login", 200, "{\"token\":\"t\",\"tokenType\":\"Bearer\","
                + "\"expiresAt\":\"2026-12-18T20:00:00Z\",\"user\":" + String.format(USER, username, fullName, admin) + "}");
        robot.clickOn("#username").write(username);
        robot.clickOn("#password").write("secret-password");
        robot.clickOn("#signInButton");
        WaitForAsyncUtils.waitForFxEvents();
        robot.sleep(300);
        WaitForAsyncUtils.waitForFxEvents();
    }
}
