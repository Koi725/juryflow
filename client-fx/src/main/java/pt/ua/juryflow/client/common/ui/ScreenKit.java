package pt.ua.juryflow.client.common.ui;

import java.math.BigDecimal;
import java.util.function.Function;
import javafx.beans.property.SimpleStringProperty;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.layout.VBox;

/** Small builders shared by the defence, grading and administration screens. */
public final class ScreenKit {

    private ScreenKit() {
    }

    public static void setShown(Node node, boolean shown) {
        node.setManaged(shown);
        node.setVisible(shown);
    }

    public static Label label(String text, String... styleClasses) {
        Label label = new Label(text);
        label.getStyleClass().addAll(styleClasses);
        return label;
    }

    public static Label wrapped(String text, String... styleClasses) {
        Label label = label(text, styleClasses);
        label.setWrapText(true);
        return label;
    }

    public static VBox emptyState(String title, String body) {
        VBox box = new VBox(label(title, "empty-title"), wrapped(body));
        box.getStyleClass().add("empty-state");
        return box;
    }

    /** A number without trailing zeros: "10", "7.5". */
    public static String plain(BigDecimal value) {
        return value == null ? "" : value.stripTrailingZeros().toPlainString();
    }

    public static <T> TableColumn<T, String> column(String title, double width, Function<T, String> text) {
        TableColumn<T, String> column = new TableColumn<>(title);
        column.setPrefWidth(width);
        column.setCellValueFactory(cell -> new SimpleStringProperty(text.apply(cell.getValue())));
        column.setSortable(false);
        return column;
    }

    /** The columns share the full width of the table (no empty strip on the right). */
    public static void fit(javafx.scene.control.TableView<?> table) {
        table.setColumnResizePolicy(javafx.scene.control.TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
    }

    /** Dates typed and shown as yyyy-mm-dd, the way the API takes them. */
    public static void isoDates(javafx.scene.control.DatePicker picker) {
        picker.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(java.time.LocalDate date) {
                return date == null ? "" : date.toString();
            }

            @Override
            public java.time.LocalDate fromString(String text) {
                try {
                    return text == null || text.isBlank() ? null : java.time.LocalDate.parse(text.trim());
                } catch (java.time.format.DateTimeParseException e) {
                    return null;
                }
            }
        });
    }

    /** Shows a field message under a control; an empty message hides it. */
    public static void fieldError(Label error, String message) {
        boolean has = message != null && !message.isBlank();
        error.setText(has ? message : "");
        setShown(error, has);
    }
}
