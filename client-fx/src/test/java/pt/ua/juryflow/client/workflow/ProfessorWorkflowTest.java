package pt.ua.juryflow.client.workflow;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import javafx.scene.Scene;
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
import pt.ua.juryflow.client.JuryFlowApp;
import pt.ua.juryflow.client.common.AppContext;
import pt.ua.juryflow.client.common.model.Role;
import pt.ua.juryflow.client.common.model.UserResponse;
import pt.ua.juryflow.client.common.ui.Screen;
import pt.ua.juryflow.client.support.Snapshots;
import pt.ua.juryflow.client.support.StubServer;

/** The professor screens through the real views against a stub server. */
@ExtendWith(ApplicationExtension.class)
class ProfessorWorkflowTest {

    private static String project(long id, String theme, String state) {
        return "{\"id\":" + id + ",\"editionId\":1,\"theme\":\"" + theme + "\",\"summary\":\"A long enough summary of the project goals.\","
                + "\"state\":\"" + state + "\",\"members\":[{\"id\":5,\"fullName\":\"Ana Costa\"},{\"id\":6,\"fullName\":\"Bruno Reis\"}],"
                + "\"supervisor\":{\"id\":9,\"fullName\":\"Marta Silva\"},\"reviewComment\":null,"
                + "\"createdAt\":\"2026-03-01T10:00:00Z\",\"updatedAt\":\"2026-04-02T09:30:00Z\"}";
    }

    private static final String MILESTONE = "{\"id\":2,\"editionId\":1,\"name\":\"Intermediate report\","
            + "\"description\":\"d\",\"deadline\":\"2026-05-01T22:00:00Z\",\"position\":1,\"type\":\"INTERMEDIATE\"}";
    private static final String SUBMISSION = "{\"id\":11,\"projectId\":7,\"milestoneId\":2,\"version\":2,"
            + "\"submittedAt\":\"2026-04-20T10:00:00Z\",\"submittedBy\":{\"id\":5,\"fullName\":\"Ana Costa\"},\"fileName\":\"report.pdf\","
            + "\"fileSizeKb\":2,\"sizeBytes\":2048,\"status\":\"SUBMITTED\",\"late\":true,\"comments\":[]}";
    private static final String ITEM = "{\"project\":" + project(7, "Smart campus parking", "IN_PROGRESS")
            + ",\"milestone\":" + MILESTONE + ",\"submission\":" + SUBMISSION + "}";

    private final StubServer stub = new StubServer()
            .on("GET", "/api/health", 200, "{\"status\":\"UP\",\"database\":\"UP\",\"version\":\"1.2.0\"}");
    private Scene scene;
    private AppContext context;

    @Start
    void start(Stage stage) {
        scene = JuryFlowApp.createScene();
        context = JuryFlowApp.createContext(scene, stub.baseUrl());
        context.session().start(new UserResponse(9L, "marta", "Marta Silva", "m@x.pt", Role.PROFESSOR, false, true, null, false));
        stage.setScene(scene);
        stage.show();
    }

    @AfterEach
    void stop() {
        stub.close();
    }

    @Test
    void dashboardListsProposalsSupervisedProjectsAndJuries(FxRobot robot) {
        stub.on("GET", "/api/projects", 200, "[" + project(3, "Library chatbot", "PROPOSED") + "]")
                .on("GET", "/api/projects/supervised", 200,
                        "[{\"project\":" + project(7, "Smart campus parking", "FINAL_SUBMITTED") + ",\"awaitingReview\":2,\"needsDefence\":true}]")
                .on("GET", "/api/defences/jury", 200, "[{\"defence\":{\"projectId\":8,\"startsAt\":\"2026-07-01T09:00:00Z\",\"room\":\"B204\","
                        + "\"durationMin\":45,\"jury\":[]},\"project\":" + project(8, "Energy dashboard", "DEFENCE_SCHEDULED") + "}]");
        open(robot, Screen.PROFESSOR_DASHBOARD, null);
        assertThat(robot.lookup("Library chatbot").tryQuery()).isPresent();
        assertThat(robot.lookup("#supervisedTable").queryTableView().getItems()).hasSize(1);
        assertThat(robot.lookup("#juryTable").queryTableView().getItems()).hasSize(1);
        assertThat(robot.lookup("2 to review").tryQuery()).isPresent();
        snapshot(robot, "professor-dashboard.png");
    }

    @Test
    void dashboardShowsEmptyStates(FxRobot robot) {
        stub.on("GET", "/api/projects", 200, "[]")
                .on("GET", "/api/projects/supervised", 200, "[]")
                .on("GET", "/api/defences/jury", 200, "[]");
        open(robot, Screen.PROFESSOR_DASHBOARD, null);
        assertThat(robot.lookup("No proposals are waiting").tryQuery()).isPresent();
        assertThat(robot.lookup("You are not on any jury").tryQuery()).isPresent();
    }

    @Test
    void proposalReviewStartsTheEvaluation(FxRobot robot) {
        stub.on("GET", "/api/projects/3", 200, project(3, "Library chatbot", "PROPOSED"))
                .on("POST", "/api/projects/3/evaluation", 200, project(3, "Library chatbot", "UNDER_EVALUATION"));
        open(robot, Screen.PROPOSAL_REVIEW, 3L);
        assertThat(robot.lookup("#title").queryAs(Label.class).getText()).isEqualTo("Library chatbot");
        snapshot(robot, "proposal-review-start.png");
        robot.clickOn("#startButton");
        robot.sleep(300);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(stub.requests().stream().anyMatch(r -> r.method().equals("POST") && r.path().equals("/api/projects/3/evaluation"))).isTrue();
    }

    @Test
    void rejectingNeedsACommentThenPostsTheDecision(FxRobot robot) {
        stub.on("GET", "/api/projects/3", 200, project(3, "Library chatbot", "UNDER_EVALUATION"))
                .on("GET", "/api/professors", 200, "[{\"id\":9,\"username\":\"marta\",\"fullName\":\"Marta Silva\",\"email\":\"m@x.pt\","
                        + "\"role\":\"PROFESSOR\",\"admin\":false,\"active\":true,\"studentNumber\":null,\"mustChangePassword\":false}]")
                .on("POST", "/api/projects/3/decision", 200, project(3, "Library chatbot", "CHANGES_REQUESTED"));
        open(robot, Screen.PROPOSAL_REVIEW, 3L);
        snapshot(robot, "proposal-review-decision.png");
        robot.clickOn("#requestChanges");
        robot.clickOn("#decideButton");
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#commentError").queryAs(Label.class).getText()).contains("5 to 1000");
        assertThat(stub.requests().stream().noneMatch(r -> r.path().endsWith("/decision"))).isTrue();
    }

    @Test
    void approvingWithoutASupervisorIsBlocked(FxRobot robot) {
        stub.on("GET", "/api/projects/3", 200, project(3, "Library chatbot", "UNDER_EVALUATION"))
                .on("GET", "/api/professors", 200, "[]");
        open(robot, Screen.PROPOSAL_REVIEW, 3L);
        robot.clickOn("#decideButton");
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#supervisorError").queryAs(Label.class).getText()).isEqualTo("Choose the supervisor");
    }

    @Test
    void reviewListAndSupersededComment(FxRobot robot) {
        stub.on("GET", "/api/deliverables/awaiting-review", 200, "[" + ITEM + "]")
                .on("GET", "/api/deliverables/11/review", 200, ITEM)
                .on("POST", "/api/deliverables/11/comments", 409, "{\"status\":409,\"code\":\"SUPERSEDED\",\"message\":\"replaced\"}");
        open(robot, Screen.DELIVERABLE_REVIEW, null);
        TableView<?> table = robot.lookup("#awaitingTable").queryTableView();
        assertThat(table.getItems()).hasSize(1);
        snapshot(robot, "deliverable-review-list.png");

        open(robot, Screen.DELIVERABLE_REVIEW, 11L);
        assertThat(robot.lookup("#title").queryAs(Label.class).getText()).isEqualTo("Intermediate report");
        robot.clickOn("#comment").write("Please add a risk chapter");
        robot.clickOn("#commentButton");
        robot.sleep(300);
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#supersededAlert").query().isVisible()).isTrue();
        assertThat(robot.lookup("#acknowledgeButton").queryButton().isDisabled()).isTrue();
        snapshot(robot, "deliverable-review-superseded.png");
    }

    private void open(FxRobot robot, Screen screen, Object param) {
        robot.interact(() -> context.navigator().go(screen, param));
        robot.sleep(300);
        WaitForAsyncUtils.waitForFxEvents();
    }

    private void snapshot(FxRobot robot, String name) {
        robot.interact(() -> Snapshots.write(scene, Path.of("target", "snapshots", name)));
    }
}
