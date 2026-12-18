package pt.ua.juryflow.client.workflow;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import org.testfx.util.WaitForAsyncUtils;
import pt.ua.juryflow.client.JuryFlowApp;
import pt.ua.juryflow.client.common.AppContext;
import pt.ua.juryflow.client.common.model.UserResponse;
import pt.ua.juryflow.client.common.model.Role;
import pt.ua.juryflow.client.common.ui.Screen;
import pt.ua.juryflow.client.support.Snapshots;
import pt.ua.juryflow.client.support.StubServer;

/** The student screens through the real views against a stub server. */
@ExtendWith(ApplicationExtension.class)
class StudentWorkflowTest {

    private static final String PROJECT = "{\"id\":7,\"editionId\":1,\"theme\":\"Smart campus parking\","
            + "\"summary\":\"A web platform that shows free parking places on the campus in real time.\","
            + "\"state\":\"IN_PROGRESS\",\"members\":[{\"id\":5,\"fullName\":\"Ana Costa\"},{\"id\":6,\"fullName\":\"Bruno Reis\"}],"
            + "\"supervisor\":{\"id\":9,\"fullName\":\"Prof. Marta Silva\"},\"reviewComment\":null,"
            + "\"createdAt\":\"2026-03-01T10:00:00Z\",\"updatedAt\":\"2026-04-02T09:30:00Z\"}";
    private static final String MILESTONE = "{\"id\":2,\"editionId\":1,\"name\":\"Intermediate report\","
            + "\"description\":\"Progress report\",\"deadline\":\"2026-05-01T22:00:00Z\",\"position\":1,\"type\":\"INTERMEDIATE\"}";
    private static final String SUBMISSION = "{\"id\":11,\"projectId\":7,\"milestoneId\":2,\"version\":1,"
            + "\"submittedAt\":\"2026-04-20T10:00:00Z\",\"submittedBy\":{\"id\":5,\"fullName\":\"Ana Costa\"},\"fileName\":\"report.pdf\","
            + "\"fileSizeKb\":2,\"sizeBytes\":2048,\"status\":\"SUBMITTED\",\"late\":false,"
            + "\"comments\":[{\"id\":1,\"author\":{\"id\":9,\"fullName\":\"Prof. Marta Silva\"},\"at\":\"2026-04-21T10:00:00Z\",\"text\":\"Add a risk chapter.\"}]}";
    private static final String EVENTS = "[{\"id\":2,\"projectId\":7,\"at\":\"2026-03-05T10:00:00Z\",\"actor\":{\"id\":9,\"fullName\":\"Prof. Marta Silva\"},"
            + "\"action\":\"APPROVED\",\"fromState\":\"UNDER_EVALUATION\",\"toState\":\"SUPERVISOR_ASSIGNED\",\"comment\":null}]";

    private final StubServer stub = new StubServer()
            .on("GET", "/api/health", 200, "{\"status\":\"UP\",\"database\":\"UP\",\"version\":\"1.2.0\"}")
            .on("GET", "/api/projects/mine", 200, "[" + PROJECT + "]")
            .on("GET", "/api/projects/7/events", 200, EVENTS)
            .on("GET", "/api/projects/7/deliverables", 200, "[{\"milestone\":" + MILESTONE + ",\"submission\":" + SUBMISSION + "}]");
    private Scene scene;
    private AppContext context;

    @Start
    void start(Stage stage) {
        scene = JuryFlowApp.createScene();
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
    void dashboardShowsTheCurrentProject(FxRobot robot) {
        open(robot, Screen.STUDENT_DASHBOARD, null);
        assertThat(robot.lookup("Smart campus parking").tryQuery()).isPresent();
        assertThat(robot.lookup("Open project").tryQuery()).isPresent();
        snapshot(robot, "student-dashboard.png");
    }

    @Test
    void dashboardWithoutProjectOffersAProposal(FxRobot robot) {
        stub.on("GET", "/api/projects/mine", 200, "[]");
        open(robot, Screen.STUDENT_DASHBOARD, null);
        assertThat(robot.lookup("You have no project yet").tryQuery()).isPresent();
        assertThat(robot.lookup("Propose a project").tryQuery()).isPresent();
    }

    @Test
    void projectDetailShowsStepperDeliverablesAndHistory(FxRobot robot) {
        open(robot, Screen.PROJECT_DETAIL, null);
        assertThat(robot.lookup("#title").queryAs(Label.class).getText()).isEqualTo("Smart campus parking");
        assertThat(robot.lookup("#stepper").queryAs(javafx.scene.layout.FlowPane.class).getChildren()).hasSize(12);
        TableView<?> table = robot.lookup("#deliverableTable").queryTableView();
        assertThat(table.getItems()).hasSize(1);
        assertThat(robot.lookup("#gradeNote").queryAs(Label.class).getText()).startsWith("Your final grade is published when the project is closed");
        snapshot(robot, "student-project.png");
    }

    @Test
    void emptyProposalFormShowsFieldErrors(FxRobot robot) {
        stub.on("GET", "/api/projects/mine", 200, "[]")
                .on("GET", "/api/editions/mine", 200, "[{\"id\":1,\"courseId\":1,\"courseCode\":\"PTDA\",\"courseName\":\"Project\",\"academicYear\":\"2025/2026\"}]")
                .on("GET", "/api/projects/candidates", 200, "[{\"id\":6,\"studentNumber\":\"101\",\"username\":\"bo\",\"fullName\":\"Bruno Reis\",\"email\":\"b@x.pt\",\"active\":true}]");
        open(robot, Screen.PROPOSAL_FORM, null);
        snapshot(robot, "proposal-form.png");
        robot.clickOn("#submitButton");
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#themeError").queryAs(Label.class).getText()).contains("5 to 120");
        assertThat(robot.lookup("#summaryError").queryAs(Label.class).getText()).contains("30 to 1500");
        assertThat(robot.lookup("#membersError").queryAs(Label.class).getText()).contains("2 to 5");
        assertThat(stub.requests().stream().noneMatch(r -> r.method().equals("POST"))).isTrue();
    }

    @Test
    void validProposalIsPosted(FxRobot robot) {
        stub.on("GET", "/api/projects/mine", 200, "[]")
                .on("GET", "/api/editions/mine", 200, "[{\"id\":1,\"courseId\":1,\"courseCode\":\"PTDA\",\"courseName\":\"Project\",\"academicYear\":\"2025/2026\"}]")
                .on("GET", "/api/projects/candidates", 200, "[{\"id\":6,\"studentNumber\":\"101\",\"username\":\"bo\",\"fullName\":\"Bruno Reis\",\"email\":\"b@x.pt\",\"active\":true}]")
                .on("POST", "/api/projects", 201, PROJECT);
        open(robot, Screen.PROPOSAL_FORM, null);
        robot.clickOn("#theme").write("Smart campus parking");
        robot.clickOn("#summary").write("A web platform that shows free parking places on the campus in real time.");
        robot.interact(() -> {
            javafx.scene.control.ComboBox<?> box = robot.lookup("#candidate").queryComboBox();
            box.getSelectionModel().selectFirst();
        });
        robot.clickOn("#addButton");
        robot.clickOn("#submitButton");
        robot.sleep(300);
        WaitForAsyncUtils.waitForFxEvents();
        var post = stub.requests().stream().filter(r -> r.method().equals("POST")).findFirst().orElseThrow();
        assertThat(post.bodyText()).contains("\"editionId\":1", "\"theme\":\"Smart campus parking\"", "\"memberIds\":[5,6]");
    }

    @Test
    void uploadSendsTheChosenFile(FxRobot robot, @TempDir Path dir) throws IOException {
        stub.on("POST", "/api/projects/7/deliverables", 201, SUBMISSION);
        Path file = Files.writeString(dir.resolve("report.pdf"), "PDF-BYTES");
        open(robot, Screen.DELIVERABLE_SUBMISSION, 2L);
        assertThat(robot.lookup("Add a risk chapter.").tryQuery()).isPresent();
        snapshot(robot, "deliverable-submission.png");
        robot.clickOn("#submitButton");
        WaitForAsyncUtils.waitForFxEvents();
        assertThat(robot.lookup("#fileError").queryAs(Label.class).getText()).isEqualTo("Choose a file to submit");

        pt.ua.juryflow.client.deliverable.DeliverableSubmissionController.usePicker(owner -> file.toFile());
        robot.clickOn("#chooseButton");
        WaitForAsyncUtils.waitForFxEvents();
        pt.ua.juryflow.client.deliverable.DeliverableSubmissionController.usePicker(null);
        assertThat(robot.lookup("#fileName").queryAs(Label.class).getText()).isEqualTo("report.pdf");
        robot.clickOn("#submitButton");
        robot.sleep(300);
        WaitForAsyncUtils.waitForFxEvents();
        var post = stub.requests().stream().filter(r -> r.method().equals("POST")).findFirst().orElseThrow();
        assertThat(post.bodyText()).contains("filename=\"report.pdf\"", "PDF-BYTES", "name=\"milestoneId\"");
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
