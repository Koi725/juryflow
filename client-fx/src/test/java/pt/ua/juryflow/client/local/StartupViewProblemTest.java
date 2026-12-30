package pt.ua.juryflow.client.local;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import org.testfx.util.WaitForAsyncUtils;
import pt.ua.juryflow.client.common.ui.StartupView;
import pt.ua.juryflow.client.local.StartupProblem.Kind;

@ExtendWith(ApplicationExtension.class)
class StartupViewProblemTest {

    private StartupView view;
    private final AtomicInteger retries = new AtomicInteger();
    private final AtomicInteger changes = new AtomicInteger();
    private final AtomicInteger quits = new AtomicInteger();

    @Start
    void start(Stage stage) {
        // The JavaFX toolkit only; the view is built and driven without showing a window (Monocle rendering is not needed).
        view = new StartupView();
    }

    private void onFx(FxRobot robot, Runnable action) {
        robot.interact(action);
        WaitForAsyncUtils.waitForFxEvents();
    }

    private Button button(String text) {
        return view.lookupAll(".button").stream().filter(Button.class::isInstance).map(Button.class::cast)
                .filter(b -> text.equals(b.getText())).findFirst().orElseThrow();
    }

    private List<String> labels() {
        return view.lookupAll(".label").stream().filter(Label.class::isInstance).map(n -> ((Label) n).getText()).toList();
    }

    @Test
    void showsMessageAdviceAndBothButtonsThatRunTheirCallbacks(FxRobot robot) {
        StartupProblem problem = StartupProblem.of(Kind.SERVER_DOWN);
        onFx(robot, () -> view.failed(problem, retries::incrementAndGet, changes::incrementAndGet));

        assertThat(labels()).contains(problem.title(), problem.advice());
        assertThat(button("Retry").isVisible()).isTrue();
        assertThat(button("Change connection").isVisible()).isTrue();

        onFx(robot, () -> button("Change connection").fire());
        assertThat(changes).hasValue(1);
        assertThat(retries).hasValue(0);

        onFx(robot, () -> button("Retry").fire());
        assertThat(retries).hasValue(1);
        assertThat(changes).hasValue(1);
    }

    @Test
    void oldFailedAndProgressStillWork(FxRobot robot) {
        onFx(robot, () -> {
            view.progress("Waiting for the server...");
            view.failed("Something broke", retries::incrementAndGet, quits::incrementAndGet);
        });
        assertThat(labels()).contains("Something broke");
        onFx(robot, () -> button("Quit").fire());
        assertThat(quits).hasValue(1);
        onFx(robot, () -> button("Try again").fire());
        assertThat(retries).hasValue(1);
    }
}
