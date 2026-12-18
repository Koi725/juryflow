package pt.ua.juryflow.client.diagnostics;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import javafx.application.Platform;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.TextInputControl;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.scene.robot.Robot;
import javafx.stage.Stage;
import javax.imageio.ImageIO;

/**
 * Switched on only by {@code --gui-check=<dir>}. Drives the real controls (sign in, menu, sign out) and grabs the real
 * window from the screen with a {@link Robot}. Writes the PNGs and {@code done.txt} (or {@code failed.txt}), then exits.
 */
public final class GuiCheck {

    private static final long STEP_TIMEOUT_MS = 90_000;
    private static final long SIGN_IN_RETRY_MS = 180_000;
    private static final long SHEET_WAIT_MS = 120_000;

    private final GuiCheckOptions options;
    private final Stage stage;
    private final Scene scene;

    private GuiCheck(GuiCheckOptions options, Stage stage) {
        this.options = options;
        this.stage = stage;
        this.scene = stage.getScene();
    }

    /** Call on the FX thread once the sign-in view is showing. Runs on its own thread so the UI keeps running. */
    public static void start(GuiCheckOptions options, Stage stage) {
        GuiCheck check = new GuiCheck(options, stage);
        Thread thread = new Thread(check::runAll, "gui-check");
        thread.setDaemon(true);
        thread.start();
    }

    private void runAll() {
        try {
            Files.createDirectories(options.outputDir());
            fx(() -> {
                // Small runner screens (1024x768): shrink the window to the screen so the whole window is in the grab.
                Rectangle2D bounds = javafx.stage.Screen.getPrimary().getVisualBounds();
                stage.setMinWidth(Math.min(stage.getMinWidth(), bounds.getWidth()));
                stage.setMinHeight(Math.min(stage.getMinHeight(), bounds.getHeight()));
                stage.setWidth(Math.min(1440, bounds.getWidth()));
                stage.setHeight(Math.min(932, bounds.getHeight()));
                stage.setX(bounds.getMinX());
                stage.setY(bounds.getMinY());
                stage.toFront();
                return null;
            });
            waitFor("login view", () -> find("#signInButton") != null);
            pause(1500);
            capture("01-login.png");

            signIn(options.student());
            waitFor("student shell", () -> find("#menu-student-dashboard") != null);
            open("#menu-student-dashboard");
            capture("02-student-dashboard.png");
            open("#menu-project-detail");
            capture("03-project-detail.png");
            signOut();

            signIn(options.professor());
            waitFor("professor shell", () -> find("#menu-professor-dashboard") != null);
            open("#menu-professor-dashboard");
            capture("04-professor-dashboard.png");
            openGradingSheet();
            capture("05-grading-sheet.png");
            open("#menu-edition-comparison");
            capture("06-edition-comparison.png");

            write(GuiCheckOptions.DONE_FILE, "ok\n");
        } catch (Throwable t) {
            StringWriter text = new StringWriter();
            t.printStackTrace(new PrintWriter(text));
            try {
                write("failed.txt", text.toString());
            } catch (IOException ignored) {
                // nothing more to do
            }
        } finally {
            // Hide the window on the FX thread first, then exit in a later pulse (avoids "Not on FX application thread" noise).
            Platform.runLater(() -> {
                stage.hide();
                Platform.runLater(Platform::exit);
            });
        }
    }

    /** Signs in through the form; a wrong-password or network failure (the demo data may still be loading) is retried. */
    private void signIn(String user) throws Exception {
        long end = System.currentTimeMillis() + SIGN_IN_RETRY_MS;
        while (true) {
            waitFor("login view", () -> find("#signInButton") != null);
            fx(() -> {
                ((TextInputControl) find("#username")).setText(user);
                ((TextInputControl) find("#password")).setText(options.password());
                ((ButtonBase) find("#signInButton")).fire();
                return null;
            });
            settle();
            if (fx(() -> find("#signOutButton") != null || find("#menu-student-dashboard") != null)) {
                return;
            }
            if (System.currentTimeMillis() > end) {
                throw new IllegalStateException("Could not sign in as " + user + " after retrying");
            }
            System.out.println("GUICHECK sign in as " + user + " failed, retrying in 5 s");
            pause(5000);
        }
    }

    /** Opens the grading sheet of the first held defence; waits for the demo data to have one (up to 2 minutes). */
    private void openGradingSheet() throws Exception {
        long end = System.currentTimeMillis() + SHEET_WAIT_MS;
        while (true) {
            open("#menu-grading-sheet");
            if (fx(() -> findByIdPrefix("open-") != null)) {
                fx(() -> {
                    ((ButtonBase) findByIdPrefix("open-")).fire();
                    return null;
                });
                settle();
                return;
            }
            if (System.currentTimeMillis() > end) {
                return; // the empty state is captured as it is
            }
            pause(8000);
            open("#menu-professor-dashboard");
        }
    }

    private void signOut() throws Exception {
        fx(() -> {
            ((ButtonBase) find("#signOutButton")).fire();
            return null;
        });
        waitFor("login view after sign out", () -> find("#signInButton") != null && find("#signOutButton") == null);
        pause(1000);
    }

    private void open(String menuId) throws Exception {
        waitFor(menuId, () -> find(menuId) != null);
        fx(() -> {
            ((ButtonBase) find(menuId)).fire();
            return null;
        });
        settle();
    }

    /** Waits until no loading overlay shows (checked twice in a row), then a short pause for layout. */
    private void settle() throws Exception {
        pause(400);
        int quiet = 0;
        long end = System.currentTimeMillis() + STEP_TIMEOUT_MS;
        while (quiet < 3) {
            if (System.currentTimeMillis() > end) {
                throw new IllegalStateException("The screen kept loading");
            }
            quiet = fx(this::loading) ? 0 : quiet + 1;
            pause(300);
        }
        pause(1200);
    }

    private boolean loading() {
        for (Node node : scene.getRoot().lookupAll(".busy-overlay")) {
            if (node.isVisible()) {
                return true;
            }
        }
        return false;
    }

    private Node find(String selector) {
        return scene.getRoot() == null ? null : scene.getRoot().lookup(selector);
    }

    private Node findByIdPrefix(String prefix) {
        for (Node node : scene.getRoot().lookupAll(".button")) {
            if (node.getId() != null && node.getId().startsWith(prefix) && node.isVisible()) {
                return node;
            }
        }
        return null;
    }

    private void capture(String name) throws Exception {
        BufferedImage image = fx(() -> {
            stage.toFront();
            Rectangle2D screen = javafx.stage.Screen.getPrimary().getVisualBounds();
            double x = Math.max(stage.getX(), screen.getMinX());
            double y = Math.max(stage.getY(), screen.getMinY());
            double w = Math.min(stage.getX() + stage.getWidth(), screen.getMaxX()) - x;
            double h = Math.min(stage.getY() + stage.getHeight(), screen.getMaxY()) - y;
            System.out.println("GUICHECK " + name + " stage=" + stage.getX() + "," + stage.getY() + " "
                    + stage.getWidth() + "x" + stage.getHeight() + " screen=" + screen);
            WritableImage grab = new Robot().getScreenCapture(null, x, y, w, h);
            return toBuffered(grab);
        });
        Files.createDirectories(options.outputDir());
        ImageIO.write(image, "png", options.outputDir().resolve(name).toFile());
    }

    static BufferedImage toBuffered(WritableImage image) {
        int width = (int) image.getWidth();
        int height = (int) image.getHeight();
        BufferedImage buffered = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        PixelReader reader = image.getPixelReader();
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                buffered.setRGB(x, y, reader.getArgb(x, y) & 0xFFFFFF);
            }
        }
        return buffered;
    }

    private void write(String name, String text) throws IOException {
        Files.createDirectories(options.outputDir());
        Files.writeString(Path.of(options.outputDir().toString(), name), text, StandardCharsets.UTF_8);
    }

    private void waitFor(String what, BooleanSupplier condition) throws Exception {
        long end = System.currentTimeMillis() + STEP_TIMEOUT_MS;
        while (!fx(() -> condition.getAsBoolean())) {
            if (System.currentTimeMillis() > end) {
                throw new IllegalStateException("Timed out waiting for " + what);
            }
            pause(250);
        }
    }

    private static void pause(long millis) throws InterruptedException {
        Thread.sleep(millis);
    }

    private static <T> T fx(Callable<T> action) throws Exception {
        CompletableFuture<T> result = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                result.complete(action.call());
            } catch (Throwable t) {
                result.completeExceptionally(t);
            }
        });
        try {
            return result.get(60, TimeUnit.SECONDS);
        } catch (java.util.concurrent.ExecutionException e) {
            throw e.getCause() instanceof Exception ex ? ex : e;
        }
    }
}
