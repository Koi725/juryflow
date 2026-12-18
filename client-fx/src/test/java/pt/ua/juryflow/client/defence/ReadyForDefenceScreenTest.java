package pt.ua.juryflow.client.defence;

import static org.assertj.core.api.Assertions.assertThat;

import javafx.scene.control.Label;
import javafx.scene.control.TextField;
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
class ReadyForDefenceScreenTest {

    private static String project(int id, String theme) {
        return "{\"id\":" + id + ",\"editionId\":7,\"theme\":\"" + theme + "\",\"summary\":\"s\",\"state\":\"FINAL_SUBMITTED\","
                + "\"members\":[],\"supervisor\":{\"id\":2,\"fullName\":\"Prof. Sup\"},\"reviewComment\":null,"
                + "\"createdAt\":\"2026-10-01T10:00:00Z\",\"updatedAt\":\"2026-10-01T10:00:00Z\"}";
    }

    private final StubServer stub = ScreenHarness.stub()
            .on("GET", "/api/professors", 200, "[]")
            .on("GET", "/api/defences", 200, "[]")
            .on("GET", "/api/projects/supervised", 200, "[{\"project\":" + project(11, "Supervised robot") + ",\"awaitingReview\":0,\"needsDefence\":true},"
                    + "{\"project\":" + project(12, "Not ready") + ",\"awaitingReview\":0,\"needsDefence\":false}]")
            .on("GET", "/api/projects", 200, "[" + project(11, "Supervised robot") + "," + project(13, "Admin only drone") + "]")
            .on("GET", "/api/projects/13", 200, project(13, "Admin only drone"))
            .on("GET", "/api/projects/13/defence", 204, null);
    private final ScreenHarness harness = new ScreenHarness();

    @Start
    void start(Stage stage) {
        harness.open(stage, stub, Screen.DEFENCE_SCHEDULING, null);
    }

    @AfterEach
    void stop() {
        stub.close();
    }

    private void settle(FxRobot robot) {
        robot.sleep(500);
        WaitForAsyncUtils.waitForFxEvents();
    }

    @Test
    void listsSupervisedProjectsThatNeedADefenceAndTheAdminsFinalSubmitted(FxRobot robot) {
        settle(robot);
        assertThat(robot.lookup("#ready-11").tryQuery()).isPresent();
        assertThat(robot.lookup("#ready-13").tryQuery()).isPresent();
        assertThat(robot.lookup("#ready-12").tryQuery()).isEmpty();
        assertThat(stub.requests().stream().anyMatch(r -> r.path().equals("/api/projects")
                && "states=FINAL_SUBMITTED".equals(r.query()))).isTrue();
        robot.interact(() -> harness.snapshot("defence-ready"));
    }

    @Test
    void pickingAProjectOpensItsEmptyScheduleForm(FxRobot robot) {
        settle(robot);
        robot.clickOn("#ready-13");
        settle(robot);
        assertThat(robot.lookup("#formTitle").queryAs(Label.class).getText()).isEqualTo("Schedule - Admin only drone");
        assertThat(robot.lookup("#roomField").queryAs(TextField.class).getText()).isEmpty();
    }
}
