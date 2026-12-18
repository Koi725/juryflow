package pt.ua.juryflow.client.minutes;

import static org.assertj.core.api.Assertions.assertThat;

import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.layout.VBox;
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
class MinutesScreenTest {

    private static String minutes(String state, boolean official) {
        return "{\"projectId\":5,\"projectState\":\"" + state + "\",\"projectTitle\":\"Smart campus\",\"course\":\"PTDA\",\"academicYear\":\"2026/2027\","
                + "\"startsAt\":\"2027-01-20T10:30:00Z\",\"room\":\"B101\",\"durationMin\":60,\"supervisor\":{\"id\":1,\"fullName\":\"Prof. Sup\"},"
                + "\"jury\":[{\"id\":2,\"fullName\":\"Ana\"},{\"id\":3,\"fullName\":\"Bruno\"},{\"id\":4,\"fullName\":\"Carla\"}],"
                + "\"students\":[{\"id\":9,\"fullName\":\"Student One\",\"studentNumber\":\"100001\"},{\"id\":10,\"fullName\":\"Student Two\",\"studentNumber\":\"100002\"}],"
                + "\"attendance\":[{\"person\":{\"id\":9,\"fullName\":\"Student One\"},\"role\":\"STUDENT\",\"present\":true}],"
                + "\"times\":[{\"party\":\"Group\",\"plannedMin\":30,\"usedMin\":28}],"
                + "\"behaviour\":[{\"student\":{\"id\":9,\"fullName\":\"Student One\"},\"note\":\"Well prepared\"}],"
                + "\"criteria\":[{\"criterionId\":1,\"name\":\"Report\",\"weight\":60,\"scaleMin\":0,\"scaleMax\":20,\"averages\":[{\"student\":{\"id\":9,\"fullName\":\"Student One\"},\"average\":15.5}]}],"
                + "\"finals\":[{\"student\":{\"id\":9,\"fullName\":\"Student One\"},\"memberGrades\":[15,16,15.5],\"finalGrade\":15.5}],"
                + "\"scaleMax\":20,\"official\":" + official + "}";
    }

    private final StubServer stub = ScreenHarness.stub()
            .on("GET", "/api/projects/5/minutes", 200, minutes("GRADED", true).replace("\"official\":true", "\"official\":false"))
            .on("POST", "/api/projects/5/close", 200, minutes("CLOSED", true));
    private final ScreenHarness harness = new ScreenHarness();

    @Start
    void start(Stage stage) {
        harness.open(stage, stub, Screen.MINUTES, 5L);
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
    void draftIsMarkedAndAGradedProjectCanBeClosed(FxRobot robot) {
        settle(robot);
        assertThat(robot.lookup("#officialBadge").queryAs(Label.class).getText()).isEqualTo("Draft");
        assertThat(robot.lookup("#draftNotice").queryAs(VBox.class).isVisible()).isTrue();
        assertThat(robot.lookup("#closeButton").queryAs(Button.class).isVisible()).isTrue();
        assertThat(robot.lookup("#finalsTable").queryAs(TableView.class).getItems()).hasSize(1);
        robot.interact(() -> harness.snapshot("minutes"));
    }

    @Test
    void closingConfirmsAndTurnsTheMinutesOfficial(FxRobot robot) {
        settle(robot);
        robot.clickOn("#closeButton");
        settle(robot);
        robot.type(javafx.scene.input.KeyCode.ENTER);
        settle(robot);
        assertThat(stub.requests().stream().filter(r -> r.method().equals("POST") && r.path().endsWith("/close"))).hasSize(1);
        assertThat(robot.lookup("#officialBadge").queryAs(Label.class).getText()).isEqualTo("Official");
        assertThat(robot.lookup("#closeButton").queryAs(Button.class).isVisible()).isFalse();
    }
}
