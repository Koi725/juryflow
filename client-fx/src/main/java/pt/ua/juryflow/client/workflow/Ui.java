package pt.ua.juryflow.client.workflow;

import java.util.function.Consumer;
import java.util.function.Function;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/** Small builders shared by the workflow screens, so every screen uses the same theme classes. */
public final class Ui {

    private static final double ROW_HEIGHT = 40;

    private Ui() {
    }

    public static Label label(String text, String... styleClasses) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.getStyleClass().addAll(styleClasses);
        return label;
    }

    public static Button button(String text, String styleClass, Runnable action) {
        Button button = new Button(text);
        button.getStyleClass().add(styleClass);
        button.setOnAction(e -> action.run());
        return button;
    }

    public static VBox card(String title, Node... content) {
        VBox card = new VBox();
        card.getStyleClass().add("card");
        if (title != null) {
            card.getChildren().add(label(title, "card-title"));
        }
        card.getChildren().addAll(content);
        return card;
    }

    public static VBox emptyState(String title, String text, Node... actions) {
        VBox box = new VBox(label(title, "empty-title"), label(text, "muted"));
        box.getStyleClass().add("empty-state");
        if (actions.length > 0) {
            HBox row = new HBox(actions);
            row.getStyleClass().add("actions");
            row.setAlignment(javafx.geometry.Pos.CENTER);
            box.getChildren().add(row);
        }
        return box;
    }

    public static VBox stat(String value, String caption) {
        VBox box = new VBox(label(value, "stat-value"), label(caption, "stat-label"));
        box.getStyleClass().addAll("card", "stat-card");
        return box;
    }

    public static <S> TableColumn<S, String> textColumn(String title, double width, Function<S, String> value) {
        return pt.ua.juryflow.client.common.ui.Tables.textColumn(title, width, value);
    }

    public static <S> TableColumn<S, S> nodeColumn(String title, double width, Function<S, Node> node) {
        TableColumn<S, S> column = new TableColumn<>(title);
        column.setPrefWidth(width);
        // A column of buttons (no title) never cuts its buttons; a badge column keeps room for a short badge.
        double min = title.isEmpty() ? width : Math.min(width, 130);
        column.getProperties().put(pt.ua.juryflow.client.common.ui.Tables.MIN_WIDTH_KEY, min);
        column.setMinWidth(min);
        column.setSortable(false);
        column.setCellValueFactory(cell -> new javafx.beans.property.SimpleObjectProperty<>(cell.getValue()));
        column.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(S item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty || item == null ? null : node.apply(item));
            }
        });
        return column;
    }

    private static final double HEADER_HEIGHT = 38;

    /** A table exactly as tall as its header and rows (the screen scrolls, the table does not). */
    public static <S> void fit(TableView<S> table) {
        table.setFixedCellSize(ROW_HEIGHT);
        int rows = Math.max(table.getItems().size(), 1);
        double height = HEADER_HEIGHT + ROW_HEIGHT * rows + 5;
        table.setPrefHeight(height);
        table.setMinHeight(height);
        table.setMaxHeight(height);
        pt.ua.juryflow.client.common.ui.Tables.fit(table);
        if (!table.getProperties().containsKey("tables.empty")) {
            pt.ua.juryflow.client.common.ui.Tables.showEmpty(table, "Nothing to show yet.");
        }
    }

    /** "Times in Europe/Lisbon": dates are shown in the computer's time zone. */
    public static Label zoneHint() {
        return label("Times in " + java.time.ZoneId.systemDefault().getId(), "field-hint");
    }

    public static void show(Node node, boolean visible) {
        node.setVisible(visible);
        node.setManaged(visible);
    }

    public static void text(Label label, String text) {
        label.setText(text == null ? "" : text);
        show(label, text != null && !text.isBlank());
    }

    public static <T> Consumer<T> ignore() {
        return value -> { };
    }
}
