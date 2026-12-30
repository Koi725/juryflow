package pt.ua.juryflow.client.admin;

import static org.assertj.core.api.Assertions.assertThat;

import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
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

@ExtendWith(ApplicationExtension.class)
class LoginActivityScreenTest {

    private static String page(int number, String user, boolean ok) {
        return "{\"items\":[{\"id\":" + (number + 1) + ",\"userId\":5,\"username\":\"" + user + "\",\"success\":" + ok + ",\"failureReason\":"
                + (ok ? "null" : "\"WRONG_PASSWORD\"") + ",\"address\":\"10.0.0.2\",\"at\":\"2027-01-05T08:00:00Z\"}],"
                + "\"page\":" + number + ",\"size\":20,\"totalElements\":21,\"totalPages\":2}";
    }

    private final StubServer stub = ScreenHarness.stub().on("GET", "/api/admin/audit/logins", 200, page(0, "marta", true));
    private final ScreenHarness harness = new ScreenHarness();

    @Start
    void start(Stage stage) {
        harness.open(stage, stub, Screen.LOGIN_ACTIVITY, null);
    }

    @AfterEach
    void stop() {
        stub.close();
    }

    private static String attempt(int id, String user, boolean ok, String reason, String at) {
        return "{\"id\":" + id + ",\"userId\":5,\"username\":\"" + user + "\",\"success\":" + ok + ",\"failureReason\":"
                + (reason == null ? "null" : "\"" + reason + "\"") + ",\"address\":\"10.0.0.2\",\"at\":\"" + at + "\"}";
    }

    @Test
    void columnsSortAndDatesReadLikeTheRestOfTheApp(FxRobot robot) {
        stub.on("GET", "/api/admin/audit/logins", 200, "{\"items\":["
                + attempt(1, "marta", true, null, "2026-12-30T14:00:00Z") + ","
                + attempt(2, "ghost", false, "SOMETHING_NEW", "2026-12-29T09:30:00Z") + ","
                + attempt(3, "paulo", false, "WRONG_PASSWORD", "2027-01-05T08:00:00Z")
                + "],\"page\":0,\"size\":20,\"totalElements\":3,\"totalPages\":1}");
        robot.interact(() -> harness.context.navigator().refresh(null));
        robot.sleep(500);
        WaitForAsyncUtils.waitForFxEvents();
        TableView<?> table = robot.lookup("#table").queryAs(TableView.class);
        assertThat(AdminTestKit.texts(table, "When")).allMatch(text -> text.matches(AdminTestKit.DATE_PATTERN));
        assertThat(AdminTestKit.texts(table, "When").get(0)).isEqualTo(AdminTestKit.shown("2026-12-30T14:00:00Z"));
        robot.interact(() -> AdminTestKit.sort(table, "When", true));
        assertThat(AdminTestKit.texts(table, "Username")).containsExactly("ghost", "marta", "paulo");
        robot.interact(() -> AdminTestKit.sort(table, "When", false));
        assertThat(AdminTestKit.texts(table, "Username")).containsExactly("paulo", "marta", "ghost");
        robot.interact(() -> AdminTestKit.sort(table, "Username", true));
        assertThat(AdminTestKit.texts(table, "Username")).containsExactly("ghost", "marta", "paulo");
        assertThat(AdminTestKit.texts(table, "Reason")).containsExactly("Other reason", "—", "Wrong password");
        assertThat(table.getColumns().stream().allMatch(TableColumn::isSortable)).isTrue();
    }

    @Test
    void pagesThroughTheAttempts(FxRobot robot) {
        robot.sleep(500);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#pageLabel").queryAs(Label.class).getText()).startsWith("Page 1 of 2");
        assertThat(robot.lookup("#previousButton").queryAs(Button.class).isDisabled()).isTrue();
        robot.interact(() -> harness.snapshot("login-activity"));
        stub.on("GET", "/api/admin/audit/logins", 200, page(1, "ghost", false));
        robot.clickOn("#nextButton");
        robot.sleep(500);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(stub.lastRequest().query()).isEqualTo("page=1&size=20");
        assertThat(robot.lookup("#pageLabel").queryAs(Label.class).getText()).startsWith("Page 2 of 2");
        assertThat(robot.lookup("#nextButton").queryAs(Button.class).isDisabled()).isTrue();
        assertThat(robot.lookup("#table").queryAs(TableView.class).getItems()).hasSize(1);
    }
}
