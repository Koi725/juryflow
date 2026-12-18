package pt.ua.juryflow.client.defence;

import static org.assertj.core.api.Assertions.assertThat;

import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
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
class DefenceSessionScreenTest {

    private static final String SESSION = "{\"projectId\":5,\"attendance\":[{\"person\":{\"id\":9,\"fullName\":\"Student One\"},\"role\":\"STUDENT\",\"present\":true},"
            + "{\"person\":{\"id\":1,\"fullName\":\"Ana\"},\"role\":\"JURY\",\"present\":false}],"
            + "\"times\":[{\"party\":\"Group\",\"plannedMin\":30,\"usedMin\":0}],"
            + "\"behaviour\":[{\"student\":{\"id\":9,\"fullName\":\"Student One\"},\"note\":\"\"}],\"closed\":false}";

    private final StubServer stub = ScreenHarness.stub()
            .on("GET", "/api/defences/jury", 200, "[]")
            .on("GET", "/api/projects/5", 200, "{\"id\":5,\"editionId\":7,\"theme\":\"Smart campus\",\"summary\":\"s\",\"state\":\"DEFENCE_SCHEDULED\","
                    + "\"members\":[],\"supervisor\":null,\"reviewComment\":null,\"createdAt\":\"2026-10-01T10:00:00Z\",\"updatedAt\":\"2026-10-01T10:00:00Z\"}")
            .on("GET", "/api/projects/5/session", 200, SESSION)
            .on("PUT", "/api/projects/5/session", 200, SESSION)
            .on("POST", "/api/projects/5/session/close", 200, SESSION.replace("\"closed\":false", "\"closed\":true"));
    private final ScreenHarness harness = new ScreenHarness();

    @Start
    void start(Stage stage) {
        harness.open(stage, stub, Screen.DEFENCE_SESSION, 5L);
    }

    @AfterEach
    void stop() {
        stub.close();
    }

    private void settle(FxRobot robot) {
        robot.sleep(400);
        WaitForAsyncUtils.waitForFxEvents();
    }

    @Test
    void theHeadingShowsTheThemeAndEmptyNotesHaveAnExplanation(FxRobot robot) {
        settle(robot);
        assertThat(robot.lookup("#projectTitle").queryAs(Label.class).getText()).isEqualTo("Smart campus");
        stub.on("GET", "/api/projects/5/session", 200, SESSION.replace(
                "\"behaviour\":[{\"student\":{\"id\":9,\"fullName\":\"Student One\"},\"note\":\"\"}]", "\"behaviour\":[]"));
        robot.interact(() -> harness.context.navigator().refresh(5L));
        settle(robot);
        assertThat(robot.lookup("No behaviour notes to write").tryQuery()).isPresent();
    }

    @Test
    void closingNeedsAJuryMemberPresent(FxRobot robot) {
        settle(robot);
        robot.interact(() -> harness.snapshot("defence-session"));
        robot.clickOn("#closeButton");
        settle(robot);
        assertThat(robot.lookup("#attendanceError").queryAs(Label.class).getText()).isEqualTo("At least one jury member must be present");
        assertThat(stub.requests().stream().filter(r -> r.path().endsWith("/close"))).isEmpty();
    }

    @Test
    void savingSendsTheAttendanceAndTimes(FxRobot robot) {
        settle(robot);
        robot.clickOn("#present-1-JURY");
        assertThat(robot.lookup("#present-1-JURY").queryAs(CheckBox.class).isSelected()).isTrue();
        robot.doubleClickOn("#used-0").write("25");
        robot.clickOn("#saveButton");
        settle(robot);
        StubServer.Recorded put = stub.requests().stream().filter(r -> r.method().equals("PUT")).findFirst().orElseThrow();
        assertThat(put.bodyText()).contains("\"personId\":1,\"role\":\"JURY\",\"present\":true", "\"usedMin\":25", "\"studentId\":9");
    }

    @Test
    void closingAsksForConfirmationThenOpensTheGrading(FxRobot robot) {
        settle(robot);
        robot.clickOn("#present-1-JURY");
        robot.clickOn("#closeButton");
        settle(robot);
        robot.type(javafx.scene.input.KeyCode.ENTER);
        settle(robot);
        assertThat(stub.requests().stream().filter(r -> r.path().endsWith("/session/close"))).hasSize(1);
        assertThat(robot.lookup("#gradeButton").tryQuery()).isPresent();
        assertThat(robot.lookup("#saveButton").queryButton().isDisabled()).isTrue();
    }
}
