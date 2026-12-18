package pt.ua.juryflow.client.shell;

import static org.assertj.core.api.Assertions.assertThat;

import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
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
import pt.ua.juryflow.client.help.HelpPanel;
import pt.ua.juryflow.client.support.StubServer;

/** The shell around every screen: menu per role, F1 help, sign out, and what a 401 does. */
@ExtendWith(ApplicationExtension.class)
class ShellNavigationTest {

    private static final String USER = "{\"id\":%d,\"username\":\"%s\",\"fullName\":\"%s\",\"email\":\"x@x.pt\","
            + "\"role\":\"%s\",\"admin\":%s,\"active\":true,\"studentNumber\":null,\"mustChangePassword\":false}";

    private final StubServer stub = new StubServer()
            .on("GET", "/api/health", 200, "{\"status\":\"UP\",\"database\":\"UP\",\"version\":\"1.2.0\"}")
            .on("POST", "/api/auth/logout", 204, null);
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
    void studentSeesOnlyTheStudentMenu(FxRobot robot) {
        signInAs(robot, "ana", "Ana Silva", "STUDENT", false);
        assertThat(present(robot, "#menu-student-dashboard")).isTrue();
        assertThat(present(robot, "#menu-proposal-form")).isTrue();
        assertThat(present(robot, "#menu-professor-dashboard")).isFalse();
        assertThat(present(robot, "#menu-edition-admin")).isFalse();
        assertThat(robot.lookup(".user-role").queryAs(Label.class).getText()).isEqualTo("Student");
    }

    @Test
    void professorSeesTheProfessorMenuButNoAdministration(FxRobot robot) {
        signInAs(robot, "carlos", "Carlos Mendes", "PROFESSOR", false);
        assertThat(present(robot, "#menu-professor-dashboard")).isTrue();
        assertThat(present(robot, "#menu-grading-sheet")).isTrue();
        assertThat(present(robot, "#menu-student-dashboard")).isFalse();
        assertThat(present(robot, "#menu-edition-admin")).isFalse();
        assertThat(present(robot, "#menu-login-activity")).isFalse();
    }

    @Test
    void administratorAlsoSeesAdministration(FxRobot robot) {
        signInAs(robot, "marta", "Marta Costa", "PROFESSOR", true);
        assertThat(present(robot, "#menu-professor-dashboard")).isTrue();
        assertThat(present(robot, "#menu-edition-admin")).isTrue();
        assertThat(present(robot, "#menu-students-admin")).isTrue();
        assertThat(present(robot, "#menu-login-activity")).isTrue();
        assertThat(robot.lookup(".user-role").queryAs(Label.class).getText()).contains("Administrator");
    }

    @Test
    void f1TogglesTheHelpPanel(FxRobot robot) {
        signInAs(robot, "ana", "Ana Silva", "STUDENT", false);
        HelpPanel panel = robot.lookup(n -> n instanceof HelpPanel).query();
        assertThat(panel.isVisible()).isFalse();
        robot.press(KeyCode.F1).release(KeyCode.F1);
        settle(robot);
        assertThat(panel.isVisible()).isTrue();
        robot.press(KeyCode.F1).release(KeyCode.F1);
        settle(robot);
        assertThat(panel.isVisible()).isFalse();
    }

    @Test
    void signOutReturnsToTheLogin(FxRobot robot) {
        signInAs(robot, "ana", "Ana Silva", "STUDENT", false);
        robot.clickOn("#signOutButton");
        settle(robot);
        assertThat(present(robot, "#signInButton")).isTrue();
        assertThat(present(robot, "#menu-student-dashboard")).isFalse();
        assertThat(robot.lookup("#notice").queryAs(Label.class).getText()).isEqualTo("You signed out.");
        assertThat(context.session().isSignedIn()).isFalse();
    }

    @Test
    void aRejectedTokenReturnsToTheLoginWithANotice(FxRobot robot) throws Exception {
        signInAs(robot, "ana", "Ana Silva", "STUDENT", false);
        stub.on("GET", "/api/me", 401, "{\"code\":\"UNAUTHORIZED\",\"message\":\"expired\"}");
        Thread call = new Thread(() -> {
            try {
                context.services().auth().me();
            } catch (RuntimeException expected) {
                // the 401 is what this test wants
            }
        });
        call.start();
        call.join();
        settle(robot);
        assertThat(present(robot, "#signInButton")).isTrue();
        assertThat(robot.lookup("#notice").queryAs(Label.class).getText()).isEqualTo("Your session ended. Please sign in again.");
        assertThat(context.session().isSignedIn()).isFalse();
    }

    private void signInAs(FxRobot robot, String username, String fullName, String role, boolean admin) {
        String user = String.format(USER, 7, username, fullName, role, admin);
        stub.on("POST", "/api/auth/login", 200, "{\"token\":\"t\",\"tokenType\":\"Bearer\","
                + "\"expiresAt\":\"2026-12-18T20:00:00Z\",\"user\":" + user + "}");
        robot.clickOn("#username").write(username);
        robot.clickOn("#password").write("secret-password");
        robot.clickOn("#signInButton");
        settle(robot);
    }

    private static void settle(FxRobot robot) {
        WaitForAsyncUtils.waitForFxEvents();
        robot.sleep(300);
        WaitForAsyncUtils.waitForFxEvents();
    }

    private static boolean present(FxRobot robot, String query) {
        return robot.lookup(query).tryQuery().isPresent();
    }
}
