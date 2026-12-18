package pt.ua.juryflow.client.admin;

import static org.assertj.core.api.Assertions.assertThat;

import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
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
class EditionAdminScreenTest {

    private static final String CRITERIA = "{\"criteria\":[{\"id\":1,\"editionId\":7,\"name\":\"Report\",\"weight\":60,\"scaleMin\":0,\"scaleMax\":20,\"position\":1},"
            + "{\"id\":2,\"editionId\":7,\"name\":\"Presentation\",\"weight\":40,\"scaleMin\":0,\"scaleMax\":10,\"position\":2}],"
            + "\"totalWeight\":100,\"complete\":true,\"locked\":%s}";

    private final StubServer stub = ScreenHarness.stub()
            .on("GET", "/api/courses", 200, "[{\"id\":3,\"code\":\"PTDA\",\"name\":\"Projeto em Tecnologias\"}]")
            .on("GET", "/api/courses/3/editions", 200, "[{\"id\":7,\"courseId\":3,\"courseCode\":\"PTDA\",\"courseName\":\"Projeto\",\"academicYear\":\"2026/2027\"}]")
            .on("GET", "/api/editions/7/milestones", 200, "[{\"id\":1,\"editionId\":7,\"name\":\"Final delivery\",\"description\":null,\"deadline\":\"2027-01-10T23:59:00Z\",\"position\":1,\"type\":\"FINAL\"}]")
            .on("DELETE", "/api/editions/7", 409, "{\"code\":\"EDITION_NOT_EMPTY\",\"message\":\"x\"}");
    private final ScreenHarness harness = new ScreenHarness();

    @Start
    void start(Stage stage) {
        stub.on("GET", "/api/editions/7/criteria", 200, String.format(CRITERIA, "true"));
        harness.open(stage, stub, Screen.EDITION_ADMIN, null);
    }

    @AfterEach
    void stop() {
        stub.close();
    }

    private void settle(FxRobot robot) {
        robot.sleep(400);
        WaitForAsyncUtils.waitForFxEvents();
    }

    private void openEdition(FxRobot robot) {
        settle(robot);   // the first course and its newest edition are selected on open
    }

    @Test
    void opensWithTheNewestEditionSelectedAndActionsFollowTheSelection(FxRobot robot) {
        openEdition(robot);
        assertThat(robot.lookup("#editionCard").queryAs(VBox.class).isVisible()).isTrue();
        assertThat(robot.lookup("#editionDeleteButton").queryAs(Button.class).isDisabled()).isFalse();
        assertThat(robot.lookup("#milestoneDeleteButton").queryAs(Button.class).isDisabled()).isTrue();
        assertThat(robot.lookup("#yearField").queryAs(TextField.class).getText()).isEqualTo("2026/2027");
        robot.clickOn("New edition");
        assertThat(robot.lookup("#editionDeleteButton").queryAs(Button.class).isDisabled()).isTrue();
        assertThat(robot.lookup("#editionCard").queryAs(VBox.class).isVisible()).isFalse();
    }

    @Test
    void milestoneTypesAreReadable(FxRobot robot) {
        openEdition(robot);
        javafx.scene.control.ComboBox<?> picker = robot.lookup("#milestoneType").queryAs(javafx.scene.control.ComboBox.class);
        assertThat(picker.getConverter().toString(null)).isEmpty();
        @SuppressWarnings("unchecked")
        javafx.util.StringConverter<Object> converter = (javafx.util.StringConverter<Object>) picker.getConverter();
        assertThat(picker.getItems()).extracting(converter::toString).containsExactly("Intermediate", "Final");
        assertThat(robot.lookup("Intermediate").tryQuery()).isPresent();   // the picker's selected value
        assertThat(robot.lookup("Final").tryQuery()).isPresent();          // the milestone table's Type cell
        assertThat(robot.lookup("INTERMEDIATE").tryQuery()).isEmpty();
        assertThat(robot.lookup("FINAL").tryQuery()).isEmpty();
    }

    @Test
    void lockedCriteriaAreReadOnly(FxRobot robot) {
        openEdition(robot);
        robot.clickOn("Grading criteria");
        settle(robot);
        assertThat(robot.lookup("#lockedNotice").queryAs(VBox.class).isVisible()).isTrue();
        assertThat(robot.lookup("#crit-name-0").queryAs(TextField.class).isEditable()).isFalse();
        assertThat(robot.lookup("#crit-weight-1").queryAs(TextField.class).isEditable()).isFalse();
        assertThat(robot.lookup("#saveCriteriaButton").queryAs(Button.class).isDisabled()).isTrue();
        assertThat(robot.lookup("#addCriterionButton").queryAs(Button.class).isDisabled()).isTrue();
        assertThat(robot.lookup("#totalLabel").queryAs(Label.class).getText()).contains("100 / 100");
        robot.interact(() -> harness.snapshot("edition-admin-locked"));
    }

    @Test
    void criteriaOffByOneAreRefusedBeforeTheServer(FxRobot robot) {
        stub.on("GET", "/api/editions/7/criteria", 200, String.format(CRITERIA, "false"));
        robot.interact(() -> harness.context.navigator().refresh(null));
        openEdition(robot);
        robot.clickOn("Grading criteria");
        settle(robot);
        assertThat(robot.lookup("#crit-name-0").queryAs(TextField.class).isEditable()).isTrue();
        robot.doubleClickOn("#crit-weight-1").write("39");
        assertThat(robot.lookup("#totalLabel").queryAs(Label.class).getText()).contains("99 / 100");
        robot.clickOn("#saveCriteriaButton");
        settle(robot);
        assertThat(robot.lookup("#criteriaError").queryAs(Label.class).getText()).contains("they must add up to 100");
        assertThat(stub.requests().stream().filter(r -> r.method().equals("PUT"))).isEmpty();
    }

    @Test
    void anEditionWithDataCannotBeDeleted(FxRobot robot) {
        openEdition(robot);
        robot.interact(() -> harness.snapshot("edition-admin"));
        stub.on("GET", "/api/editions/7/criteria", 200, String.format(CRITERIA, "true"));
        robot.clickOn("#editionDeleteButton");
        settle(robot);
        // the confirmation dialog: confirm, then the explanation dialog
        robot.type(javafx.scene.input.KeyCode.ENTER);
        settle(robot);
        assertThat(stub.requests().stream().anyMatch(r -> r.method().equals("DELETE") && r.path().equals("/api/editions/7"))).isTrue();
        robot.type(javafx.scene.input.KeyCode.ENTER);
        settle(robot);
    }
}
