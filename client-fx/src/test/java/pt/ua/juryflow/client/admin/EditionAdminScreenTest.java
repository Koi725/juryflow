package pt.ua.juryflow.client.admin;

import static org.assertj.core.api.Assertions.assertThat;

import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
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
import pt.ua.juryflow.client.common.ui.Tables;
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

    private static final String TWO_MILESTONES = "[{\"id\":1,\"editionId\":7,\"name\":\"Final delivery\",\"description\":null,"
            + "\"deadline\":\"2027-01-10T23:59:00Z\",\"position\":2,\"type\":\"FINAL\"},"
            + "{\"id\":2,\"editionId\":7,\"name\":\"Proposal\",\"description\":null,\"deadline\":\"2026-12-30T14:00:00Z\",\"position\":1,"
            + "\"type\":\"INTERMEDIATE\"}]";

    private void reopen(FxRobot robot) {
        robot.interact(() -> harness.context.navigator().refresh(null));
        settle(robot);
    }

    @Test
    void milestonesSortAndShowReadableDates(FxRobot robot) {
        stub.on("GET", "/api/editions/7/milestones", 200, TWO_MILESTONES);
        reopen(robot);
        TableView<?> table = robot.lookup("#milestonesTable").queryAs(TableView.class);
        robot.interact(() -> AdminTestKit.sort(table, "Deadline", true));
        assertThat(AdminTestKit.texts(table, "Name")).containsExactly("Proposal", "Final delivery");
        assertThat(AdminTestKit.texts(table, "Deadline")).containsExactly(AdminTestKit.shown("2026-12-30T14:00:00Z"),
                AdminTestKit.shown("2027-01-10T23:59:00Z"));
        assertThat(AdminTestKit.texts(table, "Deadline")).allMatch(text -> text.matches(AdminTestKit.DATE_PATTERN));
        robot.interact(() -> AdminTestKit.sort(table, "Deadline", false));
        assertThat(AdminTestKit.texts(table, "Name")).containsExactly("Final delivery", "Proposal");
        robot.interact(() -> AdminTestKit.sort(table, "Name", true));
        assertThat(AdminTestKit.texts(table, "Name")).containsExactly("Final delivery", "Proposal");
        robot.interact(() -> AdminTestKit.sort(table, "Order", true));
        assertThat(AdminTestKit.texts(table, "Order")).containsExactly("1", "2");
        for (String id : new String[] {"#coursesTable", "#editionsTable", "#milestonesTable"}) {
            TableView<?> each = robot.lookup(id).queryAs(TableView.class);
            assertThat(each.getColumns().stream().allMatch(TableColumn::isSortable)).isTrue();
        }
    }

    @Test
    void noMilestonesShowsWhatToDoNext(FxRobot robot) {
        stub.on("GET", "/api/editions/7/milestones", 200, "[]");
        reopen(robot);
        TableView<?> table = robot.lookup("#milestonesTable").queryAs(TableView.class);
        assertThat(table.getItems()).isEmpty();
        assertThat(Tables.emptyText(table)).contains("No milestone yet");
        assertThat(robot.lookup("Add the deadlines students deliver against. One of them can be the final submission.").tryQuery()).isPresent();
    }

    @Test
    void emptyFormsShowFieldErrorsNextToTheFields(FxRobot robot) {
        openEdition(robot);
        robot.clickOn("#editionNewButton");
        robot.clickOn("#editionSaveButton");
        assertThat(robot.lookup("#yearError").queryAs(Label.class).getText()).isNotBlank();
        robot.clickOn("#courseNewButton");
        robot.clickOn("#courseSaveButton");
        assertThat(robot.lookup("#courseCodeError").queryAs(Label.class).getText()).startsWith("Code is required");
        assertThat(robot.lookup("#courseNameError").queryAs(Label.class).getText()).startsWith("Name is required");
        assertThat(stub.requests().stream().filter(r -> r.method().equals("POST"))).isEmpty();
    }

    @Test
    void enterSavesTheCourse(FxRobot robot) {
        stub.on("POST", "/api/courses", 201, "{\"id\":4,\"code\":\"BD\",\"name\":\"Bases de Dados\"}");
        openEdition(robot);
        robot.clickOn("#courseNewButton");
        AdminTestKit.setText(robot, "#courseCode", "BD");
        AdminTestKit.setText(robot, "#courseName", "Bases de Dados");
        AdminTestKit.press(robot, "#courseName", KeyCode.ENTER);
        settle(robot);
        assertThat(stub.requests().stream().anyMatch(r -> r.method().equals("POST") && r.path().equals("/api/courses"))).isTrue();
    }

    @Test
    void escapeWithUnsavedEditsAsksBeforeRestoringTheCourse(FxRobot robot) {
        openEdition(robot);
        AdminTestKit.setText(robot, "#courseName", "Projeto em Tecnologias 2");
        AdminTestKit.pressAndWait(robot, "#courseName", KeyCode.ESCAPE);
        assertThat(AdminTestKit.dialogOpen(robot)).isTrue();
        AdminTestKit.answer(robot, "Cancel");   // the edit stays
        assertThat(robot.lookup("#courseName").queryAs(TextField.class).getText()).isEqualTo("Projeto em Tecnologias 2");
        AdminTestKit.pressAndWait(robot, "#courseName", KeyCode.ESCAPE);
        AdminTestKit.answer(robot, "Leave");
        assertThat(robot.lookup("#courseName").queryAs(TextField.class).getText()).isEqualTo("Projeto em Tecnologias");
        assertThat(stub.requests().stream().filter(r -> r.method().equals("PUT"))).isEmpty();
    }

    @Test
    void newCourseAsksBeforeDroppingEdits(FxRobot robot) {
        openEdition(robot);
        AdminTestKit.setText(robot, "#courseName", "Projeto em Tecnologiasx");
        javafx.application.Platform.runLater(() -> robot.lookup("#courseNewButton").queryAs(Button.class).fire());
        robot.sleep(300);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(AdminTestKit.dialogOpen(robot)).isTrue();
        AdminTestKit.answer(robot, "Cancel");
        assertThat(robot.lookup("#courseName").queryAs(TextField.class).getText()).isEqualTo("Projeto em Tecnologiasx");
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
