package pt.ua.juryflow.client.admin;

import static org.assertj.core.api.Assertions.assertThat;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import org.testfx.util.WaitForAsyncUtils;
import pt.ua.juryflow.client.common.ui.Screen;
import pt.ua.juryflow.client.support.ScreenHarness;
import pt.ua.juryflow.client.support.StubServer;

/** Error placeholder with Retry, then the empty state, then rows. */
@ExtendWith(ApplicationExtension.class)
class LoginActivityStatesTest {

    private static final String EMPTY = "{\"items\":[],\"page\":0,\"size\":20,\"totalElements\":0,\"totalPages\":0}";
    private static final String ONE = "{\"items\":[{\"id\":1,\"userId\":5,\"username\":\"marta\",\"success\":true,\"failureReason\":null,"
            + "\"address\":\"10.0.0.2\",\"at\":\"2027-01-05T08:00:00Z\"}],\"page\":0,\"size\":20,\"totalElements\":1,\"totalPages\":1}";

    private final StubServer stub = ScreenHarness.stub().on("GET", "/api/admin/audit/logins", 500,
            "{\"status\":500,\"code\":\"INTERNAL\",\"message\":\"Boom\"}");
    private final ScreenHarness harness = new ScreenHarness();

    @Start
    void start(Stage stage) {
        harness.open(stage, stub, Screen.LOGIN_ACTIVITY, null);
    }

    @AfterEach
    void stop() {
        stub.close();
    }

    private static boolean hasText(Node node, String text) {
        if (node instanceof Label label && label.getText() != null && label.getText().contains(text)) {
            return true;
        }
        return node instanceof Parent parent && parent.getChildrenUnmodifiable().stream().anyMatch(child -> hasText(child, text));
    }

    private static void settle(FxRobot robot) {
        robot.sleep(500);
        WaitForAsyncUtils.waitForFxEvents();
    }

    @Test
    @SuppressWarnings("unchecked")
    void retryReloadsAfterAnErrorAndShowsTheEmptyState(FxRobot robot) {
        settle(robot);
        TableView<Object> table = robot.lookup("#table").queryAs(TableView.class);
        assertThat(table.getItems()).isEmpty();
        assertThat(robot.lookup("#retryButton").tryQuery()).isPresent();
        int before = stub.requests().size();

        stub.on("GET", "/api/admin/audit/logins", 200, EMPTY);
        robot.clickOn("#retryButton");
        settle(robot);
        assertThat(stub.requests().size()).isGreaterThan(before);
        assertThat(hasText(table.getPlaceholder(), "No login attempts yet")).isTrue();
        assertThat(robot.lookup("#retryButton").tryQuery()).isEmpty();
    }

    @Test
    @SuppressWarnings("unchecked")
    void retryLoadsTheRows(FxRobot robot) {
        settle(robot);
        stub.on("GET", "/api/admin/audit/logins", 200, ONE);
        robot.clickOn("#retryButton");
        settle(robot);
        TableView<Object> table = robot.lookup("#table").queryAs(TableView.class);
        assertThat(table.getItems()).hasSize(1);
        assertThat(hasText(table.getPlaceholder(), "No login attempts yet")).isTrue();
    }
}
