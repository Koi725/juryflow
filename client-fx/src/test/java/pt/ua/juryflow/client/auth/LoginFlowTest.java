package pt.ua.juryflow.client.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import javafx.scene.Scene;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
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
import pt.ua.juryflow.client.common.api.ApiException;
import pt.ua.juryflow.client.support.Snapshots;
import pt.ua.juryflow.client.support.StubServer;

/** Sign-in through the real views against a stub server: wrong password, lockout, forced change, shell. */
@ExtendWith(ApplicationExtension.class)
class LoginFlowTest {

    private static final String USER = "{\"id\":5,\"username\":\"marta\",\"fullName\":\"Marta Silva\",\"email\":\"m@x.pt\","
            + "\"role\":\"PROFESSOR\",\"admin\":true,\"active\":true,\"studentNumber\":null,\"mustChangePassword\":%s}";

    private final StubServer stub = new StubServer()
            .on("GET", "/api/health", 200, "{\"status\":\"UP\",\"database\":\"UP\",\"version\":\"1.2.0\"}");
    private final AtomicInteger changed = new AtomicInteger();
    private Scene scene;
    private AppContext context;

    @Start
    void start(Stage stage) {
        scene = JuryFlowApp.createScene();
        context = JuryFlowApp.createContext(scene, stub.baseUrl(), ConnectionTexts.THIS_COMPUTER, changed::incrementAndGet);
        stage.setScene(scene);
        context.navigator().showLogin(null);
        stage.show();
    }

    @AfterEach
    void stop() {
        stub.close();
    }

    @Test
    void wrongPasswordShowsAMessage(FxRobot robot) {
        stub.on("POST", "/api/auth/login", 401, "{\"code\":\"UNAUTHORIZED\",\"message\":\"Bad credentials\"}");
        signIn(robot, "marta", "nope");
        assertThat(robot.lookup("#failureText").queryAs(Label.class).getText())
                .isEqualTo("The username or password is not correct.");
    }

    @Test
    void tooManyAttemptsPausesTheForm(FxRobot robot) {
        stub.on("POST", "/api/auth/login", 429, "{\"code\":\"TOO_MANY_ATTEMPTS\",\"message\":\"wait\"}",
                Map.of("Retry-After", "42"));
        signIn(robot, "marta", "nope");
        assertThat(robot.lookup("#failureText").queryAs(Label.class).getText()).contains("Try again in 42 seconds");
        assertThat(robot.lookup("#signInButton").queryButton().isDisabled()).isTrue();
    }

    @Test
    void firstSignInForcesThePasswordChange(FxRobot robot) {
        stub.on("POST", "/api/auth/login", 200, login("true"));
        signIn(robot, "marta", "first-password");
        assertThat(robot.lookup("#title").queryAs(Label.class).getText()).isEqualTo("Choose a new password");
        assertThat(robot.lookup("#menu").tryQuery()).isEmpty();
    }

    @Test
    void signInOpensTheShellWithTheAdminMenu(FxRobot robot) {
        stub.on("POST", "/api/auth/login", 200, login("false"));
        signIn(robot, "marta", "secret-password");
        assertThat(robot.lookup("#menu-professor-dashboard").tryQuery()).isPresent();
        assertThat(robot.lookup("#menu-login-activity").tryQuery()).isPresent();
        assertThat(robot.lookup("#menu-student-dashboard").tryQuery()).isEmpty();
        robot.interact(() -> Snapshots.write(scene, Path.of("target", "snapshots", "shell.png")));
    }

    @Test
    void loginShowsWhereTheAppIsConnected(FxRobot robot) {
        assertThat(robot.lookup("#serverLabel").queryAs(Label.class).getText()).isEqualTo("On this computer");
    }

    @Test
    void loginWithoutATargetShowsTheAddress(FxRobot robot) {
        robot.interact(() -> {
            AppContext plain = JuryFlowApp.createContext(scene, stub.baseUrl());
            plain.navigator().showLogin(null);
        });
        assertThat(robot.lookup("#serverLabel").queryAs(Label.class).getText()).isEqualTo(stub.baseUrl());
        assertThat(robot.lookup("#connectionLink").query().isVisible()).isFalse();
    }

    @Test
    void connectionSettingsLinkGoesBackToTheConnectView(FxRobot robot) {
        assertThat(robot.lookup("#connectionLink").queryAs(Hyperlink.class).getText()).isEqualTo("Connection settings");
        robot.clickOn("#connectionLink");
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(changed.get()).isEqualTo(1);
    }

    @Test
    void anyNoticeIsShownAboveTheForm(FxRobot robot) {
        assertThat(robot.lookup("#notice").query().isVisible()).isFalse();
        robot.interact(() -> context.navigator().showLogin("Please sign in again."));
        Label notice = robot.lookup("#notice").queryAs(Label.class);
        assertThat(notice.isVisible()).isTrue();
        assertThat(notice.getText()).isEqualTo("Please sign in again.");
    }

    @Test
    void anExpiredSessionLandsOnLoginWithAClearMessage(FxRobot robot) {
        stub.on("POST", "/api/auth/login", 200, login("false"));
        stub.on("GET", "/api/expired", 401, "{\"code\":\"UNAUTHORIZED\",\"message\":\"expired\"}");
        signIn(robot, "marta", "secret-password");
        assertThat(robot.lookup("#menu-professor-dashboard").tryQuery()).isPresent();
        try {
            context.services().api().get("/api/expired", Object.class);
        } catch (ApiException expected) {
            assertThat(expected.isUnauthorized()).isTrue();
        }
        WaitForAsyncUtils.waitForFxEvents();
        robot.sleep(300);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#signInButton").tryQuery()).isPresent();
        assertThat(robot.lookup("#menu").tryQuery()).isEmpty();
        Label notice = robot.lookup("#notice").queryAs(Label.class);
        assertThat(notice.isVisible()).isTrue();
        assertThat(notice.getText()).isEqualTo(ConnectionTexts.SESSION_ENDED);
        assertThat(context.session().isSignedIn()).isFalse();
    }

    @Test
    void loginViewSnapshot(FxRobot robot) {
        robot.interact(() -> Snapshots.write(scene, Path.of("target", "snapshots", "login.png")));
    }

    private void signIn(FxRobot robot, String name, String password) {
        robot.clickOn("#username").write(name);
        robot.clickOn("#password").write(password);
        robot.clickOn("#signInButton");
        WaitForAsyncUtils.waitForFxEvents();
        robot.sleep(300);
        WaitForAsyncUtils.waitForFxEvents();
    }

    private static String login(String mustChange) {
        return "{\"token\":\"t\",\"tokenType\":\"Bearer\",\"expiresAt\":\"2026-12-18T20:00:00Z\",\"user\":"
                + String.format(USER, mustChange) + "}";
    }
}
