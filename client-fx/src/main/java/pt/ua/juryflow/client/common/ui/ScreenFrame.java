package pt.ua.juryflow.client.common.ui;

import javafx.animation.PauseTransition;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

/**
 * Wraps a screen: the content, a loading overlay shown while background calls run,
 * and a message banner in the top-right corner (errors stay until closed, successes fade after a few seconds).
 */
public class ScreenFrame extends StackPane {

    private final StackPane overlay = new StackPane(new ProgressIndicator());
    private final VBox banners = new VBox(8);
    private int running;

    public ScreenFrame(Node content) {
        getStyleClass().add("screen-frame");
        overlay.getStyleClass().add("busy-overlay");
        overlay.setVisible(false);
        banners.getStyleClass().add("banner-area");
        banners.setPickOnBounds(false);
        banners.setMaxHeight(USE_PREF_SIZE);
        banners.setMaxWidth(520);
        // Floats in the top-right corner like a toast, so it never hides the page header.
        StackPane.setAlignment(banners, Pos.TOP_RIGHT);
        getChildren().addAll(content, overlay, banners);
    }

    /** Counts running calls; the overlay shows while at least one runs. */
    public void busy(boolean started) {
        running = Math.max(0, running + (started ? 1 : -1));
        overlay.setVisible(running > 0);
    }

    public boolean isBusy() {
        return running > 0;
    }

    public void show(MessageKind kind, String text) {
        show(kind, text, null);
    }

    /** Like {@link #show(MessageKind, String)}; with {@code retry} the banner has a Retry button that closes it and runs it. */
    public void show(MessageKind kind, String text, Runnable retry) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.getStyleClass().add("banner-text");
        HBox.setHgrow(label, Priority.ALWAYS);
        label.setMaxWidth(Double.MAX_VALUE);
        Button close = new Button("Close");
        close.getStyleClass().add("banner-close");
        HBox banner = new HBox(12, label);
        if (retry != null) {
            Button again = new Button("Retry");
            again.setId("bannerRetry");
            again.getStyleClass().add("banner-close");
            again.setOnAction(e -> {
                banners.getChildren().remove(banner);
                retry.run();
            });
            banner.getChildren().add(again);
        }
        banner.getChildren().add(close);
        banner.setAlignment(Pos.CENTER_LEFT);
        banner.getStyleClass().addAll("banner", kind.styleClass());
        banner.setAccessibleText(text);
        close.setOnAction(e -> banners.getChildren().remove(banner));
        if (kind == MessageKind.ERROR) {
            banners.getChildren().removeIf(node -> node.getStyleClass().contains(MessageKind.ERROR.styleClass()));
        }
        banners.getChildren().add(banner);
        if (kind == MessageKind.SUCCESS || kind == MessageKind.INFO) {
            PauseTransition fade = new PauseTransition(Duration.seconds(5));
            fade.setOnFinished(e -> banners.getChildren().remove(banner));
            fade.play();
        }
    }

    public void clearMessages() {
        banners.getChildren().clear();
    }
}
