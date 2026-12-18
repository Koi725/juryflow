package pt.ua.juryflow.client.common.ui;

import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.util.Duration;
import pt.ua.juryflow.client.common.model.WorkflowState;
import pt.ua.juryflow.client.common.text.StatusTexts;

/** A coloured label for a workflow state, with its explanation as a tooltip. */
public final class StatusBadge {

    private StatusBadge() {
    }

    public static Label of(WorkflowState state) {
        Label badge = new Label();
        apply(badge, state);
        return badge;
    }

    /** Turns an existing label (for example one declared in FXML) into the badge of {@code state}. */
    public static void apply(Label badge, WorkflowState state) {
        StatusTexts.StatusInfo info = StatusTexts.of(state);
        badge.setText(info.label());
        badge.getStyleClass().removeIf(style -> style.startsWith("badge"));
        badge.getStyleClass().addAll("badge", "badge-" + info.tone());
        Tooltip tooltip = new Tooltip(info.description());
        tooltip.setWrapText(true);
        tooltip.setMaxWidth(320);
        tooltip.setShowDelay(Duration.millis(250));
        badge.setTooltip(tooltip);
        badge.setAccessibleText(info.label() + ". " + info.description());
    }

    /** A neutral or toned badge with free text (for example "Late", "Acknowledged"). */
    public static Label text(String text, String tone) {
        Label badge = new Label(text);
        badge.getStyleClass().addAll("badge", "badge-" + tone);
        return badge;
    }
}
