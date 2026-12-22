package pt.ua.juryflow.client.workflow;

import static org.assertj.core.api.Assertions.assertThat;

import javafx.scene.Scene;
import javafx.scene.control.Button;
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
import pt.ua.juryflow.client.support.StubServer;

/** Feedback from the UI audit: confirmations, success messages, default buttons and the window size. */
@ExtendWith(ApplicationExtension.class)
class UiFeedbackTest {

    private static final String PROJECT = "{\"id\":7,\"editionId\":1,\"theme\":\"Smart campus parking\","
            + "\"summary\":\"A web platform that shows free parking places on the campus in real time.\","
            + "\"state\":\"PROPOSED\",\"members\":[{\"id\":5,\"fullName\":\"Ana Costa\"},{\"id\":6,\"fullName\":\"Bruno Reis\"}],"
            + "\"supervisor\":null,\"reviewComment\":null,"
            + "\"createdAt\":\"2026-03-01T10:00:00Z\",\"updatedAt\":\"2026-03-01T10:00:00Z\"}";

    private final StubServer stub = new StubServer()
            .on("GET", "/api/health", 200, "{\"status\":\"UP\",\"database\":\"UP\",\"version\":\"1.2.0\"}")
            .on("GET", "/api/projects/mine", 200, "[]")
            .on("GET", "/api/editions/mine", 200,
                    "[{\"id\":1,\"courseId\":1,\"courseCode\":\"PTDA\",\"courseName\":\"Project\",\"academicYear\":\"2025/2026\"}]")
            .on("GET", "/api/projects/candidates", 200,
                    "[{\"id\":6,\"studentNumber\":\"101\",\"username\":\"bo\",\"fullName\":\"Bruno Reis\",\"email\":\"b@x.pt\",\"active\":true}]")
            .on("GET", "/api/projects/7/events", 200, "[]")
            .on("GET", "/api/projects/7/deliverables", 200, "[]");
    private Stage stage;
    private AppContext context;

    @Start
    void start(Stage stage) {
        this.stage = stage;
        Scene scene = JuryFlowApp.createScene();
        context = JuryFlowApp.createContext(scene, stub.baseUrl());
        context.session().start(new UserResponse(5L, "ana", "Ana Costa", "ana@x.pt", Role.STUDENT, false, true, "100", false));
        JuryFlowApp.applyWindowLimits(stage);
        // Every test runs at the smallest supported window size.
        stage.setWidth(JuryFlowApp.MIN_WIDTH);
        stage.setHeight(JuryFlowApp.MIN_HEIGHT);
        stage.setScene(scene);
        stage.show();
    }

    @AfterEach
    void stop() throws Exception {
        stub.close();
        // The stage is shared by every TestFX class: give the next one back the full 1440 x 900 scene size.
        org.testfx.api.FxToolkit.setupFixture(() -> {
            stage.setMinWidth(0);
            stage.setMinHeight(0);
            stage.setWidth(1440);
            stage.setHeight(900);
        });
    }

    @Test
    void windowCannotShrinkBelowTheDesignSize(FxRobot robot) {
        assertThat(stage.getMinWidth()).isEqualTo(1024);
        assertThat(stage.getMinHeight()).isEqualTo(700);
        open(robot, Screen.PROPOSAL_FORM);
        // At that size the screen fits the width: the shell's scroll pane only scrolls vertically.
        javafx.scene.control.ScrollPane scroll = robot.lookup(".scroll-pane").queryAs(javafx.scene.control.ScrollPane.class);
        assertThat(scroll.getContent().getBoundsInLocal().getWidth()).isLessThanOrEqualTo(scroll.getViewportBounds().getWidth() + 1);
    }

    @Test
    void submittedProposalIsConfirmedOnTheProjectScreen(FxRobot robot) {
        stub.on("POST", "/api/projects", 201, PROJECT);
        open(robot, Screen.PROPOSAL_FORM);
        assertThat(robot.lookup("#submitButton").queryAs(Button.class).isDefaultButton()).isTrue();
        fillProposal(robot);
        fire(robot, robot.lookup("#submitButton").queryButton());
        settle(robot);
        assertThat(context.navigator().current()).isEqualTo(Screen.PROJECT_DETAIL);
        assertThat(robot.lookup("Proposal submitted. You are notified when the professors decide.").tryQuery()).isPresent();
    }

    @Test
    void cancelAsksBeforeDiscardingTypedText(FxRobot robot) {
        open(robot, Screen.PROPOSAL_FORM);
        robot.clickOn("#theme").write("Smart campus parking");
        Button cancel = cancel(robot);
        // The confirmation waits for an answer, so it is opened without blocking the robot.
        javafx.application.Platform.runLater(cancel::fire);
        settle(robot);
        assertThat(robot.lookup("Discard your changes?").tryQuery()).isPresent();
        robot.type(KeyCode.ESCAPE);
        settle(robot);
        assertThat(context.navigator().current()).isEqualTo(Screen.PROPOSAL_FORM);
    }

    @Test
    void cancelOnAnUntouchedFormLeavesWithoutAsking(FxRobot robot) {
        open(robot, Screen.PROPOSAL_FORM);
        fire(robot, cancel(robot));
        settle(robot);
        assertThat(robot.lookup("Discard your changes?").tryQuery()).isEmpty();
        assertThat(context.navigator().current()).isEqualTo(Screen.STUDENT_DASHBOARD);
    }

    private void fillProposal(FxRobot robot) {
        robot.clickOn("#theme").write("Smart campus parking");
        robot.interact(() -> robot.lookup("#summary").queryAs(javafx.scene.control.TextArea.class)
                .setText("A web platform that shows free parking places on the campus in real time."));
        robot.interact(() -> robot.lookup("#candidate").queryComboBox().getSelectionModel().selectFirst());
        fire(robot, robot.lookup("#addButton").queryButton());
    }

    private static Button cancel(FxRobot robot) {
        return robot.lookup(".button").queryAllAs(Button.class).stream()
                .filter(b -> "Cancel".equals(b.getText()) && b.isVisible() && b.getScene() != null)
                .findFirst().orElseThrow();
    }

    /** Buttons below the fold at 1024x700 are pressed directly rather than clicked. */
    private static void fire(FxRobot robot, Button button) {
        robot.interact(button::fire);
        settle(robot);
    }

    private void open(FxRobot robot, Screen screen) {
        robot.interact(() -> context.navigator().go(screen, null));
        settle(robot);
    }

    private static void settle(FxRobot robot) {
        robot.sleep(300);
        WaitForAsyncUtils.waitForFxEvents();
    }
}
