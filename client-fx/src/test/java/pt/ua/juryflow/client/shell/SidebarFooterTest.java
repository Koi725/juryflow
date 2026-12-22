package pt.ua.juryflow.client.shell;

import static org.assertj.core.api.Assertions.assertThat;

import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.layout.Region;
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

/** The sidebar footer: change password and sign out look like sidebar items and do their job. */
@ExtendWith(ApplicationExtension.class)
class SidebarFooterTest {

    private static final String USER = "{\"id\":7,\"username\":\"ana\",\"fullName\":\"Ana Silva\",\"email\":\"x@x.pt\","
            + "\"role\":\"STUDENT\",\"admin\":false,\"active\":true,\"studentNumber\":null,\"mustChangePassword\":false}";

    private final StubServer stub = new StubServer()
            .on("GET", "/api/health", 200, "{\"status\":\"UP\",\"database\":\"UP\",\"version\":\"1.2.0\"}")
            .on("POST", "/api/auth/logout", 204, null)
            .on("POST", "/api/auth/login", 200, "{\"token\":\"t\",\"tokenType\":\"Bearer\","
                    + "\"expiresAt\":\"2026-12-18T20:00:00Z\",\"user\":" + USER + "}");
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
    void footerButtonsAreFullWidthSidebarItems(FxRobot robot) {
        signIn(robot);
        Button change = robot.lookup("#changePasswordButton").queryButton();
        Button signOut = robot.lookup("#signOutButton").queryButton();
        Region footer = (Region) change.getParent();
        double inner = footer.getWidth() - footer.snappedLeftInset() - footer.snappedRightInset();

        for (Button button : new Button[] {change, signOut}) {
            assertThat(button.getStyleClass()).contains("sidebar-link").doesNotContain("button-primary", "button-ghost");
            assertThat(button.getMaxWidth()).isGreaterThanOrEqualTo(Double.MAX_VALUE);
            assertThat(button.getWidth()).isCloseTo(inner, org.assertj.core.data.Offset.offset(1.0));
            assertThat(button.getAlignment()).isEqualTo(Pos.CENTER_LEFT);
            assertThat(button.getGraphic()).isNotNull();
            assertThat(button.getGraphic().getStyleClass()).contains("sidebar-glyph");
        }
        assertThat(signOut.getStyleClass()).contains("sign-out");
    }

    @Test
    void changePasswordOpensTheAccountScreen(FxRobot robot) {
        signIn(robot);
        robot.clickOn("#changePasswordButton");
        settle(robot);
        assertThat(robot.lookup("#currentPassword").tryQuery()).isPresent();
        assertThat(robot.lookup("#newPassword").tryQuery()).isPresent();
        assertThat(context.session().isSignedIn()).isTrue();
    }

    @Test
    void signOutEndsTheSession(FxRobot robot) {
        signIn(robot);
        robot.clickOn("#signOutButton");
        settle(robot);
        assertThat(robot.lookup("#signInButton").tryQuery()).isPresent();
        assertThat(robot.lookup("#signOutButton").tryQuery()).isEmpty();
        assertThat(context.session().isSignedIn()).isFalse();
    }

    private void signIn(FxRobot robot) {
        robot.clickOn("#username").write("ana");
        robot.clickOn("#password").write("secret-password");
        robot.clickOn("#signInButton");
        settle(robot);
    }

    private static void settle(FxRobot robot) {
        WaitForAsyncUtils.waitForFxEvents();
        robot.sleep(300);
        WaitForAsyncUtils.waitForFxEvents();
    }
}
