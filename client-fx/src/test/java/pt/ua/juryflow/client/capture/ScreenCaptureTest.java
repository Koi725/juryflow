package pt.ua.juryflow.client.capture;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.stage.Stage;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import org.testfx.util.WaitForAsyncUtils;
import pt.ua.juryflow.client.JuryFlowApp;
import pt.ua.juryflow.client.common.AppContext;
import pt.ua.juryflow.client.common.model.ProjectResponse;
import pt.ua.juryflow.client.common.model.WorkflowState;
import pt.ua.juryflow.client.common.ui.Screen;
import pt.ua.juryflow.client.support.Snapshots;

/**
 * Screenshots of the seeded demo data only (no test data is created): signs in with the demo accounts, opens each screen on
 * the demo project that shows the interesting state, and writes 1440 x 900 PNGs. Skipped unless {@code -Dcapture.baseUrl}
 * and {@code -Dcapture.password} are set (scripts/fx-capture.sh does it). Output folder: {@code -Dcapture.out}.
 *
 * <ul>
 *   <li>{@code <out>/NN-<screen>.png}: the main set, NN is the position of the screen in the {@link Screen} enum + 2</li>
 *   <li>{@code <out>/extra/<name>.png}: other roles and states of the same screens</li>
 *   <li>{@code <out>/full/}: the same screens at full height, for pages taller than the window</li>
 * </ul>
 */
@Tag("capture")
@ExtendWith(ApplicationExtension.class)
class ScreenCaptureTest {

    private static final String SMART = "Smart campus occupancy monitor";
    private static final String LIBRARY = "Library seat booking app";
    private static final String WELLBEING = "Student wellbeing check-in";
    private static final String TUTORING = "Peer tutoring marketplace";
    private static final String ROUTES = "Accessible route planner for the campus";
    private static final String ENERGY = "Energy dashboard for student residences";
    private static final String LOST = "Lost and found platform";
    private static final String BIKES = "Campus bike sharing analytics";

    /** One shot: who is signed in, which screen, on which project (by theme), file name, and whether it is the main set. */
    private record Shot(String user, Screen screen, String theme, String name, boolean main) {
    }

    private static String baseUrl;
    private static String password;
    private static Path out;

    private Scene scene;
    private AppContext context;

    @BeforeAll
    static void configure() {
        baseUrl = System.getProperty("capture.baseUrl");
        password = System.getProperty("capture.password");
        Assumptions.assumeTrue(baseUrl != null && !baseUrl.isBlank() && password != null && !password.isBlank(),
                "set -Dcapture.baseUrl and -Dcapture.password to capture screenshots");
        out = Path.of(System.getProperty("capture.out", "screenshots"));
    }

    @Start
    void start(Stage stage) {
        if (System.getProperty("capture.baseUrl") == null) {
            return;
        }
        scene = JuryFlowApp.createScene();
        context = JuryFlowApp.createContext(scene, baseUrl);
        stage.setScene(scene);
        context.navigator().showLogin(null);
        stage.show();
    }

    private static String main(Screen screen) {
        return "%02d-%s".formatted(screen.ordinal() + 2, screen.name().toLowerCase().replace('_', '-'));
    }

    private static Shot main(String user, Screen screen, String theme) {
        return new Shot(user, screen, theme, main(screen), true);
    }

    private static Shot extra(String user, Screen screen, String theme, String name) {
        return new Shot(user, screen, theme, name, false);
    }

    @Test
    void everyScreen(FxRobot robot) {
        List<String> problems = new ArrayList<>();
        shoot(robot, "01-login", true);

        List<Shot> shots = List.of(
                main("ana", Screen.STUDENT_DASHBOARD, null),
                main("hugo", Screen.PROPOSAL_FORM, null),
                main("ana", Screen.PROJECT_DETAIL, SMART),
                main("ana", Screen.DELIVERABLE_SUBMISSION, SMART),
                main("ana", Screen.ACCOUNT, null),
                main("carlos", Screen.PROFESSOR_DASHBOARD, null),
                main("carlos", Screen.PROPOSAL_REVIEW, WELLBEING),
                main("carlos", Screen.DELIVERABLE_REVIEW, null),
                main("carlos", Screen.EDITION_COMPARISON, null),
                main("carlos", Screen.DEFENCE_SESSION, ENERGY),
                main("rui", Screen.DEFENCE_SCHEDULING, ROUTES),
                main("rui", Screen.GRADING_SHEET, LOST),
                main("rui", Screen.MINUTES, BIKES),
                main("rui", Screen.PROJECT_STAFF, BIKES),
                main("marta", Screen.ADMIN_DASHBOARD, null),
                main("marta", Screen.EDITION_ADMIN, null),
                main("marta", Screen.STUDENTS_ADMIN, null),
                main("marta", Screen.PROFESSORS_ADMIN, null),
                main("marta", Screen.LOGIN_ACTIVITY, null),

                extra("sara", Screen.STUDENT_DASHBOARD, null, "student-closed-dashboard"),
                extra("sara", Screen.PROJECT_DETAIL, BIKES, "student-closed-project"),
                extra("hugo", Screen.PROPOSAL_FORM, null, "student-proposal-form"),
                extra("bruno", Screen.PROJECT_DETAIL, LIBRARY, "student-proposed"),
                extra("iris", Screen.PROJECT_DETAIL, TUTORING, "student-changes-requested"),
                extra("katia", Screen.PROJECT_DETAIL, ROUTES, "student-final-submitted"),
                extra("marta", Screen.PROJECT_STAFF, SMART, "admin-project-supervisor"),
                extra("marta", Screen.MINUTES, BIKES, "admin-minutes"),
                extra("rui", Screen.GRADING_SHEET, LOST, "jury-grading-fill-in"),
                extra("carlos", Screen.GRADING_SHEET, BIKES, "jury-grading-submitted"),
                extra("carlos", Screen.DEFENCE_SESSION, ENERGY, "jury-session-fill-in"),
                extra("carlos", Screen.DEFENCE_SESSION, BIKES, "jury-session-closed"),
                extra("rui", Screen.MINUTES, LOST, "jury-minutes-draft"),
                extra("sofia", Screen.PROFESSOR_DASHBOARD, null, "jury-dashboard"),
                extra("carlos", Screen.GRADING_SHEET, LOST, "supervisor-grading-readonly"),
                extra("rui", Screen.PROPOSAL_REVIEW, ROUTES, "supervisor-review-decided"));

        String current = null;
        Map<String, Long> ids = new HashMap<>();
        for (Shot shot : shots) {
            try {
                if (!shot.user().equals(current)) {
                    if (current != null) {
                        onFx(() -> {
                            context.session().end();
                            context.navigator().showLogin(null);
                        });
                        pause(robot, 300);
                    }
                    signIn(robot, shot.user());
                    current = shot.user();
                    if (ids.isEmpty() && !context.session().isStudent()) {
                        context.services().projects().list(WorkflowState.values())
                                .forEach(p -> ids.put(p.theme(), p.id()));
                    }
                }
                Object param = null;
                if (shot.theme() != null) {
                    param = ids.get(shot.theme());
                    if (param == null) {
                        param = themeOfOwn(shot);
                    }
                    if (param == null) {
                        throw new IllegalStateException("no demo project \"" + shot.theme() + "\"");
                    }
                } else if (shot.screen() == Screen.PROJECT_DETAIL || shot.screen() == Screen.DELIVERABLE_SUBMISSION) {
                    param = null;
                }
                Object target = param;
                onFx(() -> context.navigator().go(shot.screen(), target));
                pause(robot, 1300);
                if (shot.screen() == Screen.EDITION_ADMIN) {
                    selectCourseAndEdition(robot);
                }
                String file = shot.main() ? shot.name() : "extra/" + shot.name();
                shoot(robot, file, shot.main());
                shootFull(robot, shot.main() ? shot.name() : "extra-" + shot.name());
            } catch (RuntimeException e) {
                problems.add(shot.name() + ": " + e);
            }
        }
        if (!problems.isEmpty()) {
            throw new AssertionError("Screens with problems:\n" + String.join("\n", problems));
        }
    }

    /** A student sees only their own project, which the professor list does not need to contain. */
    private Object themeOfOwn(Shot shot) {
        try {
            return context.services().projects().mine().stream()
                    .filter(p -> p.theme().equals(shot.theme())).findFirst().map(ProjectResponse::id).orElse(null);
        } catch (RuntimeException e) {
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private void selectCourseAndEdition(FxRobot robot) {
        onFx(() -> ((javafx.scene.control.TableView<Object>) scene.lookup("#coursesTable")).getSelectionModel().select(0));
        pause(robot, 800);
        onFx(() -> ((javafx.scene.control.TableView<Object>) scene.lookup("#editionsTable")).getSelectionModel().select(0));
        pause(robot, 1200);
    }

    private void signIn(FxRobot robot, String username) {
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Thread login = new Thread(() -> {
            try {
                var response = context.services().auth().login(username, password);
                Platform.runLater(() -> {
                    context.session().start(response.user());
                    context.navigator().goHome();
                });
            } catch (RuntimeException e) {
                failure.set(e);
            }
        });
        login.start();
        try {
            login.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        if (failure.get() != null) {
            throw new AssertionError("cannot sign in as " + username, failure.get());
        }
        pause(robot, 1500);
    }

    /**
     * Full height of the screen that is open: the stage is made as tall as the scrolled content needs, the scene is
     * snapshotted at 1440 px width, and the stage goes back to 900. Only written when the content is taller than the window.
     */
    private void shootFull(FxRobot robot, String name) {
        javafx.scene.control.ScrollPane scroll = (javafx.scene.control.ScrollPane) scene.lookup(".screen-scroll");
        if (scroll == null || !(scroll.getContent() instanceof javafx.scene.layout.Region content)) {
            return;
        }
        double missing = content.getHeight() - scroll.getViewportBounds().getHeight();
        if (missing < 8) {
            return;
        }
        Stage stage = (Stage) scene.getWindow();
        double original = stage.getHeight();
        onFx(() -> stage.setHeight(original + Math.ceil(missing) + 16));
        pause(robot, 600);
        robot.interact(() -> Snapshots.write(scene, out.resolve("full").resolve(name + ".png")));
        System.out.println("CAPTURED full/" + name);
        onFx(() -> stage.setHeight(original));
        pause(robot, 400);
    }

    private void shoot(FxRobot robot, String name, boolean main) {
        robot.interact(() -> Snapshots.write(scene, out.resolve(name + ".png")));
        System.out.println("CAPTURED " + name);
    }

    private static void onFx(Runnable action) {
        Platform.runLater(action);
    }

    private static void pause(FxRobot robot, int millis) {
        WaitForAsyncUtils.waitForFxEvents();
        robot.sleep(millis);
        WaitForAsyncUtils.waitForFxEvents();
    }
}
