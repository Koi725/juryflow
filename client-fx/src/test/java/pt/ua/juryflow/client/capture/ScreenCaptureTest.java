package pt.ua.juryflow.client.capture;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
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
import pt.ua.juryflow.client.common.ui.Screen;
import pt.ua.juryflow.client.support.Snapshots;

/**
 * Takes a 1440 x 900 screenshot of the sign-in view and of every {@link Screen} against a real server, signed in with the
 * demo role that may open it. Skipped unless {@code -Dcapture.baseUrl} and {@code -Dcapture.password} are set
 * (scripts/fx-capture.sh does it). Output folder: {@code -Dcapture.out} (default {@code screenshots}).
 * A screen that fails to open is reported and skipped; the test fails at the end if any did.
 */
@Tag("capture")
@ExtendWith(ApplicationExtension.class)
class ScreenCaptureTest {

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

    @Test
    void everyScreen(FxRobot robot) {
        List<String> problems = new ArrayList<>();
        shoot(robot, "01-login");

        Map<String, String> roles = new LinkedHashMap<>();
        roles.put("ana", "student");
        roles.put("carlos", "professor");
        roles.put("marta", "admin");
        Map<Screen, Boolean> done = new LinkedHashMap<>();
        for (String username : roles.keySet()) {
            signIn(robot, username);
            Long projectId = projectOf(username);
            for (Screen screen : Screen.values()) {
                if (done.containsKey(screen) || !screen.audience().admits(context.session())) {
                    continue;
                }
                if (screen.audience() == pt.ua.juryflow.client.common.ui.Audience.EVERYONE && !username.equals("ana")) {
                    continue;
                }
                try {
                    Object param = needsProject(screen) ? projectFor(screen, projectId, username) : null;
                    onFx(() -> context.navigator().go(screen, param));
                    pause(robot, 1200);
                    if (screen == Screen.EDITION_ADMIN) {
                        selectCourseAndEdition(robot);
                    }
                    String name = "%02d-%s".formatted(screen.ordinal() + 2, screen.name().toLowerCase().replace('_', '-'));
                    shoot(robot, name);
                    shootFull(robot, name);
                    done.put(screen, true);
                } catch (RuntimeException e) {
                    problems.add(screen + ": " + e);
                }
            }
            onFx(() -> {
                context.session().end();
                context.navigator().showLogin(null);
            });
            pause(robot, 300);
        }
        extras(robot, problems);
        for (Screen screen : Screen.values()) {
            if (!done.containsKey(screen)) {
                problems.add(screen + ": not captured");
            }
        }
        if (!problems.isEmpty()) {
            throw new AssertionError("Screens with problems:\n" + String.join("\n", problems));
        }
    }

    /** Extra views of the project the lifecycle e2e closed ({@code -Dcapture.stateFile}); written to {@code <out>/extra}. */
    private void extras(FxRobot robot, List<String> problems) {
        String file = System.getProperty("capture.stateFile");
        if (file == null || file.isBlank()) {
            return;
        }
        java.util.Properties state = new java.util.Properties();
        try (var in = java.nio.file.Files.newInputStream(Path.of(file))) {
            state.load(in);
        } catch (java.io.IOException e) {
            problems.add("cannot read " + file);
            return;
        }
        Long project = Long.valueOf(state.getProperty("projectId"));
        Long defended = Long.valueOf(state.getProperty("defendedProjectId", state.getProperty("projectId")));
        Long scheduled = Long.valueOf(state.getProperty("scheduledProjectId", state.getProperty("projectId")));
        Object[][] steps = {
            {"alice", "STUDENT_DASHBOARD", "student-closed-dashboard", project},
            {"alice", "PROJECT_DETAIL", "student-closed-project", project},
            {"hugo", "PROPOSAL_FORM", "student-proposal-form", null},
            {"marta", "PROJECT_STAFF", "admin-project-supervisor", "IN_PROGRESS"},
            {"marta", "MINUTES", "admin-minutes", project},
            {"rui", "GRADING_SHEET", "jury-grading-fill-in", defended},
            {"rui", "GRADING_SHEET", "jury-grading-submitted", project},
            {"rui", "DEFENCE_SESSION", "jury-session-fill-in", scheduled},
            {"rui", "DEFENCE_SESSION", "jury-session-closed", project},
            {"rui", "MINUTES", "jury-minutes-draft", defended},
            {"sofia", "PROFESSOR_DASHBOARD", "jury-dashboard", null},
            {"carlos", "GRADING_SHEET", "supervisor-grading-readonly", defended},
        };
        String current = null;
        for (Object[] step : steps) {
            try {
                if (!step[0].equals(current)) {
                    if (current != null) {
                        onFx(() -> {
                            context.session().end();
                            context.navigator().showLogin(null);
                        });
                        pause(robot, 300);
                    }
                    if (step[0].equals("alice")) {
                        signInWith(robot, state.getProperty("student"), state.getProperty("password"));
                    } else {
                        signIn(robot, (String) step[0]);
                    }
                    current = (String) step[0];
                }
                Screen screen = Screen.valueOf((String) step[1]);
                Object param = step[3];
                if ("IN_PROGRESS".equals(param)) {
                    param = context.services().projects().list(pt.ua.juryflow.client.common.model.WorkflowState.IN_PROGRESS)
                            .stream().findFirst().map(ProjectResponse::id).orElse(null);
                }
                Object target = param;
                onFx(() -> context.navigator().go(screen, target));
                pause(robot, 1200);
                robot.interact(() -> Snapshots.write(scene, out.resolve("extra").resolve(step[2] + ".png")));
                System.out.println("CAPTURED extra/" + step[2]);
                shootFull(robot, "extra-" + step[2]);
            } catch (RuntimeException e) {
                problems.add("extra " + step[2] + ": " + e);
            }
        }
    }

    /** The edition screen shows milestones and criteria only after a course and an edition were picked. */
    @SuppressWarnings("unchecked")
    private void selectCourseAndEdition(FxRobot robot) {
        onFx(() -> {
            var courses = (javafx.scene.control.TableView<Object>) scene.lookup("#coursesTable");
            courses.getSelectionModel().select(0);
        });
        pause(robot, 800);
        onFx(() -> {
            var editions = (javafx.scene.control.TableView<Object>) scene.lookup("#editionsTable");
            editions.getSelectionModel().select(0);
        });
        pause(robot, 1200);
    }

    /**
     * Which project a screen of the main set opens: the closed lifecycle project for the finished views, the one at
     * DEFENCE_SCHEDULED for the session record, a pending proposal for the review form.
     */
    private Object projectFor(Screen screen, Long fallback, String username) {
        Long closed = fallback;
        Long scheduled = fallback;
        String file = System.getProperty("capture.stateFile");
        if (file != null && !file.isBlank() && java.nio.file.Files.exists(Path.of(file)) && !username.equals("ana")) {
            java.util.Properties state = new java.util.Properties();
            try (var in = java.nio.file.Files.newInputStream(Path.of(file))) {
                state.load(in);
                closed = Long.valueOf(state.getProperty("projectId"));
                scheduled = Long.valueOf(state.getProperty("scheduledProjectId"));
            } catch (java.io.IOException | RuntimeException e) {
                return fallback;
            }
        }
        return switch (screen) {
            case PROPOSAL_REVIEW -> context.services().projects().list().stream().findFirst().map(ProjectResponse::id).orElse(fallback);
            case DEFENCE_SESSION -> scheduled;
            case GRADING_SHEET, MINUTES, PROJECT_STAFF -> closed;
            default -> fallback;
        };
    }

    private static boolean needsProject(Screen screen) {
        return switch (screen) {
            case PROJECT_DETAIL, PROPOSAL_REVIEW, DEFENCE_SCHEDULING, DEFENCE_SESSION, GRADING_SHEET, MINUTES,
                    PROJECT_STAFF, DELIVERABLE_SUBMISSION -> true;
            default -> false;
        };
    }

    /** The demo project of this person: the student's own, or the first one the professor supervises. */
    private Long projectOf(String username) {
        if (username.equals("ana")) {
            return context.services().projects().mine().stream().findFirst().map(ProjectResponse::id).orElse(null);
        }
        var supervised = context.services().projects().supervised();
        return supervised.isEmpty() ? null : supervised.get(0).project().id();
    }

    private void signIn(FxRobot robot, String username) {
        signInWith(robot, username, password);
    }

    private void signInWith(FxRobot robot, String username, String secret) {
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Thread login = new Thread(() -> {
            try {
                var response = context.services().auth().login(username, secret);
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

    private void shoot(FxRobot robot, String name) {
        robot.interact(() -> Snapshots.write(scene, out.resolve(name + ".png")));
        System.out.println("CAPTURED " + out.resolve(name + ".png"));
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
