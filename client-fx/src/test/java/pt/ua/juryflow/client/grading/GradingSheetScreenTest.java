package pt.ua.juryflow.client.grading;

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
class GradingSheetScreenTest {

    private static final String SHEET = "{\"projectId\":5,\"projectTitle\":\"Smart campus\",\"projectState\":\"DEFENDED\","
            + "\"criteria\":[{\"id\":1,\"editionId\":2,\"name\":\"Report\",\"weight\":60,\"scaleMin\":0,\"scaleMax\":20},"
            + "{\"id\":2,\"editionId\":2,\"name\":\"Presentation\",\"weight\":40,\"scaleMin\":0,\"scaleMax\":10}],"
            + "\"scale\":{\"min\":0,\"max\":20},\"students\":[{\"id\":9,\"fullName\":\"Ana Costa\"},{\"id\":10,\"fullName\":\"Rui Alves\"}],"
            + "\"members\":[{\"member\":{\"id\":5,\"fullName\":\"Marta Silva\"},\"submitted\":false,\"scores\":{\"9\":{\"1\":15,\"2\":8},\"10\":{}}},"
            + "{\"member\":{\"id\":6,\"fullName\":\"Paulo Reis\"},\"submitted\":true,\"scores\":{}},"
            + "{\"member\":{\"id\":7,\"fullName\":\"Sofia Dias\"},\"submitted\":false,\"scores\":null}],\"callerId\":5,\"complete\":false}";

    private final StubServer stub = ScreenHarness.stub()
            .on("GET", "/api/projects/5/grading", 200, SHEET)
            .on("GET", "/api/projects/5/grades", 200, "[]")
            .on("PUT", "/api/projects/5/grading/scores", 200, SHEET)
            .on("POST", "/api/projects/5/grading/submit", 409, "{\"code\":\"ALREADY_SUBMITTED\",\"message\":\"locked\"}");
    private final ScreenHarness harness = new ScreenHarness();

    @Start
    void start(Stage stage) {
        harness.open(stage, stub, Screen.GRADING_SHEET, 5L);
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
    void liveGradeFollowsTheCellsAndUsesEachScale(FxRobot robot) {
        settle(robot);
        // 15/20 = 0.75 and 8/10 = 0.8: 0.6 * 0.75 + 0.4 * 0.8 = 0.77 -> 15.40
        assertThat(robot.lookup("#grade-9").queryAs(Label.class).getText()).isEqualTo("15.40");
        assertThat(robot.lookup("#grade-10").queryAs(Label.class).getText()).isEqualTo("—");
        robot.clickOn("#cell-10-1").write("10");
        robot.clickOn("#cell-10-2").write("10");
        assertThat(robot.lookup("#grade-10").queryAs(Label.class).getText()).isEqualTo("14.00");
        robot.interact(() -> harness.snapshot("grading-sheet"));
    }

    @Test
    void theFormulaIsExplainedAndTheGradeChangesWithEveryScore(FxRobot robot) {
        settle(robot);
        Label formula = robot.lookup("#formulaText").queryAs(Label.class);
        assertThat(formula.isVisible()).isTrue();
        assertThat(formula.getText()).contains("weight").contains("0 to 20");
        assertThat(robot.lookup("#grade-10").queryAs(Label.class).getText()).isEqualTo("—");
        robot.clickOn("#cell-10-1").write("20");
        robot.clickOn("#cell-10-2").write("10");
        assertThat(robot.lookup("#grade-10").queryAs(Label.class).getText()).isEqualTo("20.00");
        robot.interact(() -> robot.lookup("#cell-10-2").queryAs(TextField.class).setText("5"));
        assertThat(robot.lookup("#grade-10").queryAs(Label.class).getText()).isEqualTo("16.00");
    }

    private void fillStudentTen(FxRobot robot) {
        robot.clickOn("#cell-10-1").write("10");
        robot.clickOn("#cell-10-2").write("10");
    }

    @Test
    void submitAsksAndSaysItCannotBeChangedAfterwards(FxRobot robot) {
        stub.on("POST", "/api/projects/5/grading/submit", 200, SHEET);
        settle(robot);
        fillStudentTen(robot);
        robot.clickOn("#submitButton");
        settle(robot);
        javafx.scene.control.DialogPane pane = robot.lookup(".dialog-pane").queryAs(javafx.scene.control.DialogPane.class);
        assertThat(pane.getContentText()).contains("cannot be changed afterwards");
        robot.type(javafx.scene.input.KeyCode.ENTER);
        settle(robot);
        assertThat(stub.requests().stream().filter(r -> r.method().equals("POST") && r.path().endsWith("/submit"))).hasSize(1);
    }

    @Test
    void cancellingTheSubmitSendsNothing(FxRobot robot) {
        settle(robot);
        fillStudentTen(robot);
        robot.clickOn("#submitButton");
        settle(robot);
        robot.type(javafx.scene.input.KeyCode.ESCAPE);
        settle(robot);
        assertThat(stub.requests().stream().filter(r -> r.method().equals("POST"))).isEmpty();
    }

    @Test
    void aFailedLoadOffersRetry(FxRobot robot) {
        stub.on("GET", "/api/projects/5/grading", 500, "{\"code\":\"INTERNAL\",\"message\":\"x\"}");
        robot.interact(() -> harness.context.navigator().refresh(5L));
        settle(robot);
        assertThat(robot.lookup("#bannerRetry").tryQuery()).isPresent();
        stub.on("GET", "/api/projects/5/grading", 200, SHEET);
        robot.clickOn("#bannerRetry");
        settle(robot);
        assertThat(robot.lookup("#grade-9").queryAs(Label.class).getText()).isEqualTo("15.40");
    }

    @Test
    void theGradesTableSortsByAColumnAndExplainsWhenEmpty(FxRobot robot) {
        String grades = "[{\"student\":{\"id\":9,\"fullName\":\"Ana Costa\"},\"memberGrades\":[15.4],\"finalGrade\":15.4},"
                + "{\"student\":{\"id\":10,\"fullName\":\"Rui Alves\"},\"memberGrades\":[12],\"finalGrade\":12}]";
        String submitted = SHEET.replace("\"submitted\":false,\"scores\":{\"9\"", "\"submitted\":true,\"scores\":{\"9\"");
        stub.on("GET", "/api/projects/5/grades", 200, grades);
        stub.on("GET", "/api/projects/5/grading", 200, submitted);
        robot.interact(() -> harness.context.navigator().refresh(5L));
        settle(robot);
        @SuppressWarnings("unchecked")
        javafx.scene.control.TableView<pt.ua.juryflow.client.grading.model.FinalGradeResponse> table =
                robot.lookup("#gradesTable").queryAs(javafx.scene.control.TableView.class);
        robot.interact(() -> pt.ua.juryflow.client.common.ui.Tables.sortBy(table, table.getColumns().get(0), false));
        assertThat(table.getItems().get(0).student().fullName()).isEqualTo("Rui Alves");
        robot.interact(() -> pt.ua.juryflow.client.common.ui.Tables.sortBy(table, table.getColumns().get(0), true));
        assertThat(table.getItems().get(0).student().fullName()).isEqualTo("Ana Costa");
    }

    @Test
    void aSheetNobodySubmittedShowsAnEmptyStateToSupervisors(FxRobot robot) {
        String others = SHEET.replace("\"callerId\":5", "\"callerId\":99")
                .replace("\"submitted\":true,\"scores\":{}", "\"submitted\":false,\"scores\":null");
        stub.on("GET", "/api/projects/5/grading", 200, others);
        robot.interact(() -> harness.context.navigator().refresh(5L));
        settle(robot);
        assertThat(robot.lookup("No sheet submitted yet").tryQuery()).isPresent();
    }

    @Test
    void aScoreOutsideItsScaleIsMarkedAndGivesNoGrade(FxRobot robot) {
        settle(robot);
        robot.clickOn("#cell-9-2").write("5");   // 85 on a 0-10 scale
        assertThat(robot.lookup("#cell-9-2").queryAs(TextField.class).getStyleClass()).contains("invalid");
        assertThat(robot.lookup("#grade-9").queryAs(Label.class).getText()).isEqualTo("—");
    }

    @Test
    void savingSendsEmptyCellsAsNull(FxRobot robot) {
        settle(robot);
        robot.clickOn("#saveButton");
        settle(robot);
        StubServer.Recorded put = stub.requests().stream().filter(r -> r.method().equals("PUT")).findFirst().orElseThrow();
        assertThat(put.bodyText()).contains("\"9\":{").contains("\"10\":{\"1\":null,\"2\":null}");
    }

    @Test
    void aSupervisorSeesSubmittedSheetsReadOnly(FxRobot robot) {
        String others = SHEET.replace("\"callerId\":5", "\"callerId\":99")
                .replace("{\"member\":{\"id\":6,\"fullName\":\"Paulo Reis\"},\"submitted\":true,\"scores\":{}}",
                        "{\"member\":{\"id\":6,\"fullName\":\"Paulo Reis\"},\"submitted\":true,\"scores\":{\"9\":{\"1\":18,\"2\":9},\"10\":{\"1\":12,\"2\":6}}}")
                .replace("\"scores\":{\"9\":{\"1\":15,\"2\":8},\"10\":{}}", "\"scores\":null");
        stub.on("GET", "/api/projects/5/grading", 200, others);
        robot.interact(() -> harness.context.navigator().refresh(5L));
        settle(robot);
        assertThat(robot.lookup(".text-field").queryAll().stream().filter(n -> n.getId() != null && n.getId().startsWith("cell-"))).isEmpty();
        assertThat(robot.lookup("#editCard").queryAs(javafx.scene.layout.VBox.class).isVisible()).isFalse();
        assertThat(robot.lookup("#readOnlyCard").queryAs(javafx.scene.layout.VBox.class).isVisible()).isTrue();
        assertThat(robot.lookup("Paulo Reis").tryQuery()).isPresent();
        assertThat(robot.lookup("18.00").tryQuery()).isPresent();   // 0.9*0.6 + 0.9*0.4 = 0.9 -> 18.00
        robot.interact(() -> harness.snapshot("grading-readonly"));
    }
}
