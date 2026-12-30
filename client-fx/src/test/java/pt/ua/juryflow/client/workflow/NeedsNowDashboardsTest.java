package pt.ua.juryflow.client.workflow;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.regex.Pattern;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Labeled;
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
import pt.ua.juryflow.client.support.StubServer;

/** The three dashboards list what needs the person now first, and each item's button opens the right screen. */
@ExtendWith(ApplicationExtension.class)
class NeedsNowDashboardsTest {

    private static final Pattern TECHNICAL = Pattern.compile("[A-Z]{2,}_[A-Z_]+|\\bHTTP\\b|\\b[45]\\d\\d\\b|\\bnull\\b");
    private static final String NOTHING = "Nothing needs you right now";

    private static String project(long id, String theme, String state, String comment) {
        return "{\"id\":" + id + ",\"editionId\":1,\"theme\":\"" + theme + "\",\"summary\":\"A long enough summary of the project goals.\","
                + "\"state\":\"" + state + "\",\"members\":[{\"id\":5,\"fullName\":\"Ana Costa\"},{\"id\":6,\"fullName\":\"Bruno Reis\"}],"
                + "\"supervisor\":{\"id\":9,\"fullName\":\"Marta Silva\"},\"reviewComment\":" + (comment == null ? "null" : "\"" + comment + "\"")
                + ",\"createdAt\":\"2026-03-01T10:00:00Z\",\"updatedAt\":\"2026-04-02T09:30:00Z\"}";
    }

    private static String student(boolean temporaryPassword) {
        return "{\"id\":5,\"username\":\"ana\",\"fullName\":\"Ana Costa\",\"email\":\"a@x.pt\",\"role\":\"STUDENT\",\"admin\":false,"
                + "\"active\":true,\"studentNumber\":\"100\",\"mustChangePassword\":" + temporaryPassword + "}";
    }

    private static String page(String items, int total) {
        return "{\"items\":[" + items + "],\"page\":0,\"size\":200,\"totalElements\":" + total + ",\"totalPages\":1}";
    }

    private static final String EDITION = "{\"id\":1,\"courseId\":1,\"courseCode\":\"PTDA\",\"courseName\":\"Project\",\"academicYear\":\"2025/2026\"}";

    private final StubServer stub = new StubServer()
            .on("GET", "/api/health", 200, "{\"status\":\"UP\",\"database\":\"UP\",\"version\":\"1.2.0\"}");
    private AppContext context;
    private Scene scene;

    @Start
    void start(Stage stage) {
        scene = JuryFlowApp.createScene();
        context = JuryFlowApp.createContext(scene, stub.baseUrl());
        stage.setScene(scene);
        stage.show();
    }

    @AfterEach
    void stop() {
        stub.close();
    }

    // --- student -----------------------------------------------------------------------------

    @Test
    void studentWhoMustChangeTheProposalSeesThatFirst(FxRobot robot) {
        stub.on("GET", "/api/projects/mine", 200, "[" + project(7, "Smart campus parking", "CHANGES_REQUESTED", "Add a risk chapter.") + "]");
        openAs(robot, studentUser(), Screen.STUDENT_DASHBOARD);
        assertThat(firstCardTitle(robot)).isEqualTo("What needs you now");
        assertThat(needsRows(robot)).hasSize(1);
        assertThat(needsRows(robot).get(0).toString()).contains("Add a risk chapter.");
        press(robot, "Edit and resubmit");
        assertThat(context.navigator().current()).isEqualTo(Screen.PROPOSAL_FORM);
        assertNoTechnicalText(robot);
    }

    @Test
    void studentInProgressIsSentToTheSubmission(FxRobot robot) {
        stub.on("GET", "/api/projects/mine", 200, "[" + project(7, "Smart campus parking", "IN_PROGRESS", null) + "]");
        openAs(robot, studentUser(), Screen.STUDENT_DASHBOARD);
        press(robot, "Submit a deliverable");
        assertThat(context.navigator().current()).isEqualTo(Screen.DELIVERABLE_SUBMISSION);
    }

    @Test
    void studentWithoutProjectIsSentToTheProposalForm(FxRobot robot) {
        stub.on("GET", "/api/projects/mine", 200, "[]");
        openAs(robot, studentUser(), Screen.STUDENT_DASHBOARD);
        assertThat(robot.lookup("You have no project yet").tryQuery()).isPresent();
        press(robot, "Propose a project");
        assertThat(context.navigator().current()).isEqualTo(Screen.PROPOSAL_FORM);
    }

    @Test
    void studentWithNothingToDoSeesTheNextStep(FxRobot robot) {
        stub.on("GET", "/api/projects/mine", 200, "[" + project(7, "Smart campus parking", "DEFENCE_SCHEDULED", null) + "]");
        openAs(robot, studentUser(), Screen.STUDENT_DASHBOARD);
        assertThat(robot.lookup(NOTHING).tryQuery()).isPresent();
        assertThat(robot.lookup("#needsTable").tryQuery()).isEmpty();
        assertThat(robot.lookup("Your supervisor or the evaluators act next and you are notified. Open your project to follow its progress.").tryQuery()).isPresent();
        assertNoTechnicalText(robot);
    }

    @Test
    void studentDashboardFailureOffersRetry(FxRobot robot) {
        stub.on("GET", "/api/projects/mine", 500, "{\"status\":500,\"code\":\"INTERNAL\",\"message\":\"Boom\"}");
        openAs(robot, studentUser(), Screen.STUDENT_DASHBOARD);
        assertThat(robot.lookup("Retry").tryQuery()).isPresent();
        assertNoTechnicalText(robot);
    }

    // --- professor ---------------------------------------------------------------------------

    private void professorData() {
        stub.on("GET", "/api/projects", 200, "[" + project(3, "Library chatbot", "PROPOSED", null) + "]")
                .on("GET", "/api/projects/supervised", 200, "[{\"project\":" + project(7, "Smart campus parking", "FINAL_SUBMITTED", null)
                        + ",\"awaitingReview\":2,\"needsDefence\":true}]")
                .on("GET", "/api/defences/jury", 200, "[]");
    }

    @Test
    void professorSeesProposalsFilesAndDefencesFirst(FxRobot robot) {
        professorData();
        openAs(robot, professorUser(false), Screen.PROFESSOR_DASHBOARD);
        assertThat(firstCardTitle(robot)).isEqualTo("What needs you now");
        assertThat(needsRows(robot)).hasSize(3);
        assertThat(needsButtons(robot)).extracting(Button::getText).containsExactly("Review", "Review files", "Schedule");
        assertThat(robot.lookup("2 files to review").tryQuery()).isPresent();
        assertNoTechnicalText(robot);
    }

    @Test
    void professorButtonsOpenTheRightScreens(FxRobot robot) {
        professorData();
        Screen[] expected = {Screen.PROPOSAL_REVIEW, Screen.DELIVERABLE_REVIEW, Screen.DEFENCE_SCHEDULING};
        String[] buttons = {"Review", "Review files", "Schedule"};
        for (int i = 0; i < buttons.length; i++) {
            openAs(robot, professorUser(false), Screen.PROFESSOR_DASHBOARD);
            press(robot, buttons[i]);
            assertThat(context.navigator().current()).isEqualTo(expected[i]);
        }
    }

    @Test
    void professorWithNothingToDoSeesTheNextStep(FxRobot robot) {
        stub.on("GET", "/api/projects", 200, "[]")
                .on("GET", "/api/projects/supervised", 200, "[]")
                .on("GET", "/api/defences/jury", 200, "[]");
        openAs(robot, professorUser(false), Screen.PROFESSOR_DASHBOARD);
        assertThat(robot.lookup(NOTHING).tryQuery()).isPresent();
        press(robot, "Open deliverable reviews");
        assertThat(context.navigator().current()).isEqualTo(Screen.DELIVERABLE_REVIEW);
    }

    // --- admin -------------------------------------------------------------------------------

    private void adminData(boolean healthy) {
        String failed = "{\"id\":1,\"userId\":5,\"username\":\"ana\",\"success\":false,\"failureReason\":\"BAD_PASSWORD\","
                + "\"address\":\"10.0.0.2\",\"at\":\"" + Instant.now() + "\"}";
        stub.on("GET", "/api/courses", 200, "[{\"id\":1,\"code\":\"PTDA\",\"name\":\"Project\"}]")
                .on("GET", "/api/courses/1/editions", 200, "[" + EDITION + "]")
                .on("GET", "/api/editions/1/students", 200, healthy ? "[" + student(false) + "]" : "[]")
                .on("GET", "/api/admin/audit/logins", 200,
                        "{\"items\":[" + (healthy ? "" : failed) + "],\"page\":0,\"size\":50,\"totalElements\":1,\"totalPages\":1}");
    }

    /** The users endpoint is asked twice (students, then professors): the stub answers by path, so one body serves both. */
    private void adminUsers(String body) {
        stub.on("GET", "/api/users", 200, body);
    }

    @Test
    void adminSeesSetupAndSecurityItemsFirst(FxRobot robot) {
        adminData(false);
        adminUsers(page(student(true), 1));
        openAs(robot, adminUser(), Screen.ADMIN_DASHBOARD);
        assertThat(firstCardTitle(robot)).isEqualTo("What needs you now");
        assertThat(needsButtons(robot)).extracting(Button::getText)
                .containsExactly("Enrol students", "Open students", "See login activity");
        assertThat(robot.lookup("PTDA 2025/2026").tryQuery()).isPresent();
        assertThat(robot.lookup("1 student has not chosen a password yet").tryQuery()).isPresent();
        assertNoTechnicalText(robot);
    }

    @Test
    void adminButtonsOpenTheRightScreens(FxRobot robot) {
        adminData(false);
        adminUsers(page(student(true), 1));
        Screen[] expected = {Screen.STUDENTS_ADMIN, Screen.STUDENTS_ADMIN, Screen.LOGIN_ACTIVITY};
        String[] buttons = {"Enrol students", "Open students", "See login activity"};
        for (int i = 0; i < buttons.length; i++) {
            openAs(robot, adminUser(), Screen.ADMIN_DASHBOARD);
            press(robot, buttons[i]);
            assertThat(context.navigator().current()).isEqualTo(expected[i]);
        }
    }

    @Test
    void adminWithoutEditionsOrProfessorsIsToldToCreateThem(FxRobot robot) {
        stub.on("GET", "/api/courses", 200, "[]")
                .on("GET", "/api/users", 200, page("", 0))
                .on("GET", "/api/admin/audit/logins", 200, "{\"items\":[],\"page\":0,\"size\":50,\"totalElements\":0,\"totalPages\":0}");
        openAs(robot, adminUser(), Screen.ADMIN_DASHBOARD);
        assertThat(needsButtons(robot)).extracting(Button::getText).containsExactly("Create an edition", "Add professors");
        press(robot, "Add professors");
        assertThat(context.navigator().current()).isEqualTo(Screen.PROFESSORS_ADMIN);
    }

    @Test
    void adminWithEverythingInOrderSeesTheNextStep(FxRobot robot) {
        adminData(true);
        adminUsers(page(student(false), 1));
        openAs(robot, adminUser(), Screen.ADMIN_DASHBOARD);
        assertThat(robot.lookup(NOTHING).tryQuery()).isPresent();
        assertThat(robot.lookup("#needsTable").tryQuery()).isEmpty();
        press(robot, "Open editions");
        assertThat(context.navigator().current()).isEqualTo(Screen.EDITION_ADMIN);
        assertNoTechnicalText(robot);
    }

    @Test
    void adminDashboardFailureOffersRetry(FxRobot robot) {
        stub.on("GET", "/api/courses", 500, "{\"status\":500,\"code\":\"INTERNAL\",\"message\":\"Boom\"}");
        openAs(robot, adminUser(), Screen.ADMIN_DASHBOARD);
        assertThat(robot.lookup("Retry").tryQuery()).isPresent();
        assertNoTechnicalText(robot);
    }

    // --- helpers -----------------------------------------------------------------------------

    private static UserResponse studentUser() {
        return new UserResponse(5L, "ana", "Ana Costa", "ana@x.pt", Role.STUDENT, false, true, "100", false);
    }

    private static UserResponse professorUser(boolean admin) {
        return new UserResponse(9L, "marta", "Marta Silva", "m@x.pt", Role.PROFESSOR, admin, true, null, false);
    }

    private static UserResponse adminUser() {
        return professorUser(true);
    }

    private void openAs(FxRobot robot, UserResponse user, Screen screen) {
        robot.interact(() -> {
            context.session().start(user);
            context.navigator().go(screen, null);
        });
        robot.sleep(400);
        WaitForAsyncUtils.waitForFxEvents();
    }

    @SuppressWarnings("unchecked")
    private List<Object> needsRows(FxRobot robot) {
        TableView<Object> table = (TableView<Object>) robot.lookup("#needsTable").queryTableView();
        return List.copyOf(table.getItems());
    }

    private List<Button> needsButtons(FxRobot robot) {
        return List.copyOf(robot.lookup("#needsTable .button").queryAllAs(Button.class));
    }

    private String firstCardTitle(FxRobot robot) {
        return robot.lookup(".card-title").queryAllAs(Labeled.class).stream().findFirst().orElseThrow().getText();
    }

    /** Presses the first button with this text anywhere on the screen. */
    private void press(FxRobot robot, String text) {
        Button button = robot.lookup(".button").queryAllAs(Button.class).stream()
                .filter(b -> text.equals(b.getText())).findFirst().orElseThrow();
        robot.interact(button::fire);
        robot.sleep(300);
        WaitForAsyncUtils.waitForFxEvents();
    }

    private void assertNoTechnicalText(FxRobot robot) {
        for (Node node : robot.lookup(n -> n instanceof Labeled).queryAll()) {
            Labeled labeled = (Labeled) node;
            if (labeled.isVisible() && labeled.getText() != null) {
                assertThat(TECHNICAL.matcher(labeled.getText()).find())
                        .as("technical text in '%s'", labeled.getText()).isFalse();
            }
        }
    }
}
