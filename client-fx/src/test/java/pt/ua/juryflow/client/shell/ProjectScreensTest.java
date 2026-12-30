package pt.ua.juryflow.client.shell;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.input.KeyCode;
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
import pt.ua.juryflow.client.common.model.Role;
import pt.ua.juryflow.client.common.model.UserResponse;
import pt.ua.juryflow.client.common.ui.Screen;
import pt.ua.juryflow.client.common.ui.Tables;
import pt.ua.juryflow.client.support.StubServer;

/** Proposal form (field errors, Escape, Enter), the milestone list of a project and the review list. */
@ExtendWith(ApplicationExtension.class)
class ProjectScreensTest {

    private static final String EDITIONS = "[{\"id\":1,\"courseId\":1,\"courseCode\":\"PTDA\",\"courseName\":\"Project\","
            + "\"academicYear\":\"2025/2026\"}]";
    private static final String CANDIDATES = "[{\"id\":6,\"studentNumber\":\"101\",\"username\":\"bo\","
            + "\"fullName\":\"Bruno Reis\",\"email\":\"b@x.pt\",\"active\":true}]";

    private static String project(long id, String theme) {
        return "{\"id\":" + id + ",\"editionId\":1,\"theme\":\"" + theme + "\","
                + "\"summary\":\"A web platform that shows free parking places on the campus in real time.\","
                + "\"state\":\"IN_PROGRESS\",\"members\":[{\"id\":5,\"fullName\":\"Ana Costa\"}],"
                + "\"supervisor\":{\"id\":9,\"fullName\":\"Prof. Marta Silva\"},\"reviewComment\":null,"
                + "\"createdAt\":\"2026-03-01T10:00:00Z\",\"updatedAt\":\"2026-04-02T09:30:00Z\"}";
    }

    private static String milestone(long id, String name, String deadline) {
        return "{\"id\":" + id + ",\"editionId\":1,\"name\":\"" + name + "\",\"description\":\"d\","
                + "\"deadline\":\"" + deadline + "\",\"position\":" + id + ",\"type\":\"INTERMEDIATE\"}";
    }

    private static String submission(long id, int version, String at) {
        return "{\"id\":" + id + ",\"projectId\":7,\"milestoneId\":2,\"version\":" + version + ",\"submittedAt\":\"" + at + "\","
                + "\"submittedBy\":{\"id\":5,\"fullName\":\"Ana Costa\"},\"fileName\":\"report.pdf\",\"fileSizeKb\":2,"
                + "\"sizeBytes\":2048,\"status\":\"SUBMITTED\",\"late\":false,\"comments\":[]}";
    }

    private final StubServer stub = new StubServer()
            .on("GET", "/api/health", 200, "{\"status\":\"UP\",\"database\":\"UP\",\"version\":\"1.2.1\"}")
            .on("GET", "/api/projects/mine", 200, "[]")
            .on("GET", "/api/editions/mine", 200, EDITIONS)
            .on("GET", "/api/projects/candidates", 200, CANDIDATES);
    private AppContext context;

    @Start
    void start(Stage stage) {
        Scene scene = JuryFlowApp.createScene();
        context = JuryFlowApp.createContext(scene, stub.baseUrl());
        context.session().start(new UserResponse(5L, "ana", "Ana Costa", "ana@x.pt", Role.STUDENT, false, true, "100", false));
        stage.setScene(scene);
        stage.show();
    }

    @AfterEach
    void stop() {
        stub.close();
    }

    @Test
    void proposalFieldErrorsSitNextToTheirFields(FxRobot robot) {
        open(robot, Screen.PROPOSAL_FORM);
        robot.clickOn("#submitButton");
        WaitForAsyncUtils.waitForFxEvents();
        for (String[] pair : new String[][] {{"#theme", "#themeError"}, {"#summary", "#summaryError"}}) {
            Node field = robot.lookup(pair[0]).query();
            Label error = robot.lookup(pair[1]).queryAs(Label.class);
            assertThat(error.isVisible()).isTrue();
            assertThat(error.getText()).isNotBlank();
            assertThat(error.getParent()).isSameAs(field.getParent());
        }
        assertThat(robot.lookup("#themeError").queryAs(Label.class).getText()).contains("5 to 120");
    }

    @Test
    void escapeWithUnsavedEditsAsksFirst(FxRobot robot) {
        open(robot, Screen.PROPOSAL_FORM);
        robot.clickOn("#theme").write("Smart campus parking");
        robot.press(KeyCode.ESCAPE).release(KeyCode.ESCAPE);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(dialogButton(robot, "Discard")).isNotNull();
        robot.clickOn(dialogButton(robot, "Cancel"));
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(context.navigator().current()).isEqualTo(Screen.PROPOSAL_FORM);
        assertThat(robot.lookup("#theme").queryTextInputControl().getText()).isEqualTo("Smart campus parking");

        robot.press(KeyCode.ESCAPE).release(KeyCode.ESCAPE);
        WaitForAsyncUtils.waitForFxEvents();
        robot.clickOn(dialogButton(robot, "Discard"));
        robot.sleep(300);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(context.navigator().current()).isNotEqualTo(Screen.PROPOSAL_FORM);
    }

    @Test
    void escapeWithoutEditsLeavesWithoutAsking(FxRobot robot) {
        open(robot, Screen.PROPOSAL_FORM);
        robot.clickOn("#theme");
        robot.press(KeyCode.ESCAPE).release(KeyCode.ESCAPE);
        robot.sleep(300);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup(".app-dialog").tryQuery()).isEmpty();
        assertThat(context.navigator().current()).isNotEqualTo(Screen.PROPOSAL_FORM);
    }

    @Test
    void enterSavesTheProposal(FxRobot robot) {
        stub.on("POST", "/api/projects", 201, project(7, "Smart campus parking"));
        open(robot, Screen.PROPOSAL_FORM);
        robot.clickOn("#theme").write("Smart campus parking");
        robot.clickOn("#summary").write("A web platform that shows free parking places on the campus in real time.");
        robot.interact(() -> robot.lookup("#candidate").queryAs(ComboBox.class).getSelectionModel().selectFirst());
        robot.clickOn("#addButton");
        robot.clickOn("#theme");
        robot.press(KeyCode.ENTER).release(KeyCode.ENTER);
        robot.sleep(300);
        WaitForAsyncUtils.waitForFxEvents();
        var post = stub.requests().stream().filter(r -> r.method().equals("POST")).findFirst().orElseThrow();
        assertThat(post.bodyText()).contains("\"theme\":\"Smart campus parking\"", "\"memberIds\":[5,6]");
    }

    @Test
    void projectMilestoneListSortsAndShowsAnEmptyState(FxRobot robot) {
        stub.on("GET", "/api/projects/mine", 200, "[" + project(7, "Smart campus parking") + "]")
                .on("GET", "/api/projects/7/events", 200, "[]")
                .on("GET", "/api/projects/7/deliverables", 200, "["
                        + "{\"milestone\":" + milestone(2, "Final report", "2026-06-01T22:00:00Z") + ",\"submission\":null},"
                        + "{\"milestone\":" + milestone(3, "Analysis", "2026-04-01T22:00:00Z") + ",\"submission\":null}]");
        open(robot, Screen.PROJECT_DETAIL);
        TableView<?> table = robot.lookup("#deliverableTable").queryTableView();
        sortBy(robot, table, "Milestone", true);
        assertThat(firstColumnTexts(table)).containsExactly("Analysis", "Final report");
        sortBy(robot, table, "Deadline", false);
        assertThat(firstColumnTexts(table)).containsExactly("Final report", "Analysis");

        stub.on("GET", "/api/projects/7/deliverables", 200, "[]");
        open(robot, Screen.PROJECT_DETAIL);
        assertThat(Tables.emptyText(robot.lookup("#deliverableTable").queryTableView())).contains("No milestones yet");
    }

    @Test
    void reviewListSortsAndShowsAnEmptyState(FxRobot robot) {
        context.session().end();
        context.session().start(new UserResponse(9L, "marta", "Marta Silva", "m@x.pt", Role.PROFESSOR, false, true, null, false));
        stub.on("GET", "/api/deliverables/awaiting-review", 200, "["
                + "{\"project\":" + project(7, "Zeta app") + ",\"milestone\":" + milestone(2, "Report", "2026-05-01T22:00:00Z")
                + ",\"submission\":" + submission(11, 1, "2026-04-25T10:00:00Z") + "},"
                + "{\"project\":" + project(8, "Alpha app") + ",\"milestone\":" + milestone(2, "Report", "2026-05-01T22:00:00Z")
                + ",\"submission\":" + submission(12, 2, "2026-04-20T10:00:00Z") + "}]");
        open(robot, Screen.DELIVERABLE_REVIEW);
        TableView<?> table = robot.lookup("#awaitingTable").queryTableView();
        sortBy(robot, table, "Project", true);
        assertThat(firstColumnTexts(table)).containsExactly("Alpha app", "Zeta app");
        sortBy(robot, table, "Submitted", false);
        assertThat(firstColumnTexts(table)).containsExactly("Zeta app", "Alpha app");

        stub.on("GET", "/api/deliverables/awaiting-review", 200, "[]");
        open(robot, Screen.DELIVERABLE_REVIEW);
        assertThat(Tables.emptyText(robot.lookup("#awaitingTable").queryTableView())).contains("Nothing to review");
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void sortBy(FxRobot robot, TableView table, String title, boolean ascending) {
        TableColumn<?, ?> column = (TableColumn<?, ?>) table.getColumns().stream()
                .filter(c -> title.equals(((TableColumn<?, ?>) c).getText())).findFirst().orElseThrow();
        assertThat(column.isSortable()).isTrue();
        robot.interact(() -> Tables.sortBy(table, (TableColumn) column, ascending));
    }

    @SuppressWarnings("unchecked")
    private static List<String> firstColumnTexts(TableView<?> table) {
        TableColumn<Object, ?> first = (TableColumn<Object, ?>) table.getColumns().get(0);
        return table.getItems().stream().map(row -> String.valueOf(first.getCellData(row))).toList();
    }

    private static Button dialogButton(FxRobot robot, String text) {
        return robot.lookup(".app-dialog .button").queryAllAs(Button.class).stream()
                .filter(b -> text.equals(b.getText())).findFirst().orElse(null);
    }

    private void open(FxRobot robot, Screen screen) {
        robot.interact(() -> context.navigator().go(screen, null));
        robot.sleep(300);
        WaitForAsyncUtils.waitForFxEvents();
    }
}
