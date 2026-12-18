package pt.ua.juryflow.client.defence;

import java.util.List;
import java.util.function.Consumer;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import pt.ua.juryflow.client.common.ui.Formats;
import pt.ua.juryflow.client.common.ui.ScreenKit;
import pt.ua.juryflow.client.common.ui.StatusBadge;
import pt.ua.juryflow.client.defence.model.DefenceWithProjectResponse;

/** The list of defences shown when a project screen is opened from the menu without a project. */
public final class ProjectPicker {

    private ProjectPicker() {
    }

    public static void fill(VBox target, List<DefenceWithProjectResponse> items, String actionLabel,
                            Consumer<Long> open, String emptyTitle, String emptyBody) {
        target.getChildren().clear();
        if (items.isEmpty()) {
            target.getChildren().add(ScreenKit.emptyState(emptyTitle, emptyBody));
            return;
        }
        for (DefenceWithProjectResponse item : items) {
            Long projectId = item.defence().projectId();
            VBox text = new VBox(2);
            String theme = item.project() == null ? "Project " + projectId : item.project().theme();
            text.getChildren().add(ScreenKit.label(theme, "card-title"));
            text.getChildren().add(ScreenKit.label(Formats.dateTime(item.defence().startsAt()) + "  ·  room "
                    + item.defence().room(), "muted"));
            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            HBox row = new HBox(12, text, spacer);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("pick-row");
            if (item.project() != null && item.project().state() != null) {
                row.getChildren().add(StatusBadge.of(item.project().state()));
            }
            Button button = new Button(actionLabel);
            button.setId("open-" + projectId);
            button.getStyleClass().add("button-primary");
            button.setOnAction(event -> open.accept(projectId));
            row.getChildren().add(button);
            target.getChildren().add(row);
        }
    }

    public static Label hint(String text) {
        return ScreenKit.wrapped(text, "muted");
    }
}
