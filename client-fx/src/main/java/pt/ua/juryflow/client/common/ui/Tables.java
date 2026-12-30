package pt.ua.juryflow.client.common.ui;

import java.time.Instant;
import java.util.function.Consumer;
import java.util.function.Function;
import javafx.beans.property.SimpleStringProperty;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.OverrunStyle;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.VBox;

/**
 * Shared table behaviour: column sizing, tooltips on text cells, one date format, row opening and the
 * loading / empty / error placeholders. Screens with a search box may replace the empty text with
 * {@link #showEmpty(TableView, String)}.
 */
public final class Tables {

    /** Smallest width a column may shrink to when the table is narrow. */
    public static final double MIN_COLUMN_WIDTH = 60;
    private static final String EMPTY_KEY = "tables.empty";
    private static final String STATE_KEY = "tables.state";
    /** Column property: a minimum width that {@link #fit} keeps. */
    public static final String MIN_WIDTH_KEY = "tables.minWidth";

    private Tables() {
    }

    /** Columns share the table width (no empty strip) and keep a readable minimum width. */
    public static void fit(TableView<?> table) {
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        for (TableColumn<?, ?> column : table.getColumns()) {
            size(column, column.getPrefWidth());
        }
        if (table.getProperties().put("tables.fit", Boolean.TRUE) != null) {
            return;
        }
        table.getColumns().addListener((javafx.collections.ListChangeListener<TableColumn<?, ?>>) change -> {
            while (change.next()) {
                change.getAddedSubList().forEach(column -> size(column, column.getPrefWidth()));
            }
        });
    }

    private static void size(TableColumn<?, ?> column, double prefWidth) {
        // Columns of buttons or badges set their own minimum (Ui.nodeColumn): only text columns, which have tooltips, shrink.
        Object own = column.getProperties().get(MIN_WIDTH_KEY);
        column.setMinWidth(own instanceof Double min ? min : Math.min(MIN_COLUMN_WIDTH, prefWidth));
    }

    /** A read-only text column whose cells show the full text in a tooltip. */
    public static <T> TableColumn<T, String> textColumn(String title, double prefWidth, Function<T, String> text) {
        TableColumn<T, String> column = new TableColumn<>(title);
        column.setPrefWidth(prefWidth);
        size(column, prefWidth);
        column.setSortable(false);
        column.setCellValueFactory(cell -> new SimpleStringProperty(text.apply(cell.getValue())));
        column.setCellFactory(c -> new TooltipCell<>());
        return column;
    }

    /** A text column the person sorts by clicking its header: text ignoring case, numbers by value, a dash last. */
    public static <T> TableColumn<T, String> sortableColumn(String title, double prefWidth, Function<T, String> text) {
        TableColumn<T, String> column = textColumn(title, prefWidth, text);
        column.setSortable(true);
        column.setComparator(Tables::compareText);
        return column;
    }

    /** A date column that sorts by time, not by the shown text; rows without a date come first. */
    public static <T> TableColumn<T, String> sortableDateTimeColumn(String title, double prefWidth, Function<T, Instant> instant) {
        TableColumn<T, String> column = textColumn(title, prefWidth, row -> Formats.dateTime(instant.apply(row)));
        column.setSortable(true);
        column.setComparator((a, b) -> Formats.dateTimeOrder(a).compareTo(Formats.dateTimeOrder(b)));
        return column;
    }

    /** Orders shown cell text: numbers by value, other text ignoring case, the dash after everything. */
    static int compareText(String a, String b) {
        boolean aEmpty = a == null || a.isBlank() || Formats.EMPTY.equals(a);
        boolean bEmpty = b == null || b.isBlank() || Formats.EMPTY.equals(b);
        if (aEmpty || bEmpty) {
            return aEmpty == bEmpty ? 0 : aEmpty ? 1 : -1;
        }
        try {
            return new java.math.BigDecimal(a.trim()).compareTo(new java.math.BigDecimal(b.trim()));
        } catch (NumberFormatException e) {
            return a.compareToIgnoreCase(b);
        }
    }

    /** Sorts the table by one column now, as a click on its header does. */
    public static <T> void sortBy(TableView<T> table, TableColumn<T, ?> column, boolean ascending) {
        column.setSortType(ascending ? TableColumn.SortType.ASCENDING : TableColumn.SortType.DESCENDING);
        table.getSortOrder().setAll(java.util.List.of(column));
        table.sort();
    }

    /** The text of the table's current placeholder (the title of an empty state), or null when it is not a text. */
    public static String emptyText(TableView<?> table) {
        Node placeholder = table.getPlaceholder();
        if (placeholder instanceof Label label) {
            return label.getText();
        }
        if (placeholder instanceof VBox box) {
            return box.getChildren().stream().filter(Label.class::isInstance).map(n -> ((Label) n).getText())
                    .collect(java.util.stream.Collectors.joining(" "));
        }
        return null;
    }

    /** A text column for an instant, in the app-wide {@link Formats#dateTime(Instant)} format. */
    public static <T> TableColumn<T, String> dateTimeColumn(String title, double prefWidth, Function<T, Instant> instant) {
        return textColumn(title, prefWidth, row -> Formats.dateTime(instant.apply(row)));
    }

    /** Text cell that ellipsises long text and shows all of it in a tooltip. */
    public static final class TooltipCell<T> extends TableCell<T, String> {
        private final Tooltip tooltip = new Tooltip();

        public TooltipCell() {
            setTextOverrun(OverrunStyle.ELLIPSIS);
            tooltip.setWrapText(true);
            tooltip.setMaxWidth(420);
        }

        @Override
        protected void updateItem(String item, boolean empty) {
            super.updateItem(item, empty);
            setText(empty ? null : item);
            setTooltip(tooltipFor(empty ? null : item, tooltip));
        }
    }

    /** The tooltip to show for a cell's text: none for blank text or the dash. */
    static Tooltip tooltipFor(String text, Tooltip tooltip) {
        if (text == null || text.isBlank() || Formats.EMPTY.equals(text)) {
            return null;
        }
        tooltip.setText(text);
        return tooltip;
    }

    /** Double-click or Enter on a row opens it. */
    public static <T> void onOpen(TableView<T> table, Consumer<T> open) {
        table.setRowFactory(t -> {
            TableRow<T> row = new TableRow<>();
            row.setOnMouseClicked(event -> {
                if (event.getButton() == MouseButton.PRIMARY && event.getClickCount() == 2 && !row.isEmpty()) {
                    open.accept(row.getItem());
                }
            });
            return row;
        });
        table.setOnKeyPressed(event -> {
            T selected = table.getSelectionModel().getSelectedItem();
            if (event.getCode() == KeyCode.ENTER && selected != null) {
                open.accept(selected);
                event.consume();
            }
        });
        table.getStyleClass().add("table-openable");
    }

    // --- placeholders -----------------------------------------------------------------------

    /** Sets the empty-state placeholder kept for when the table has no rows. */
    public static void empty(TableView<?> table, Node placeholder) {
        table.getProperties().put(EMPTY_KEY, placeholder);
        if (!"loading".equals(table.getProperties().get(STATE_KEY)) && !"error".equals(table.getProperties().get(STATE_KEY))) {
            table.setPlaceholder(placeholder);
        }
    }

    public static void empty(TableView<?> table, String title, String body) {
        empty(table, ScreenKit.emptyState(title, body));
    }

    /** Shows a one-line empty text now (e.g. "No results for 'x'."), replacing the stored one. */
    public static void showEmpty(TableView<?> table, String text) {
        Label label = ScreenKit.wrapped(text, "muted");
        VBox box = new VBox(label);
        box.getStyleClass().addAll("empty-state", "table-state-empty");
        table.getProperties().remove(STATE_KEY);
        empty(table, box);
    }

    /** "Loading…" with a spinner, while the rows are fetched. */
    public static void showLoading(TableView<?> table) {
        ProgressIndicator spinner = new ProgressIndicator();
        spinner.setMaxSize(24, 24);
        VBox box = new VBox(spinner, ScreenKit.label("Loading…", "muted"));
        box.getStyleClass().addAll("empty-state", "table-state-loading");
        table.getProperties().put(STATE_KEY, "loading");
        table.setPlaceholder(box);
    }

    /** Rows arrived: the empty-state placeholder is back. */
    public static void showLoaded(TableView<?> table) {
        table.getProperties().remove(STATE_KEY);
        Object stored = table.getProperties().get(EMPTY_KEY);
        if (stored instanceof Node node) {
            table.setPlaceholder(node);
        }
    }

    /** The load failed: the message and a Retry button that runs {@code retry}. */
    public static void showError(TableView<?> table, String message, Runnable retry) {
        Button button = new Button("Retry");
        button.getStyleClass().add("button");
        button.setId("retryButton");
        button.setOnAction(event -> retry.run());
        VBox box = new VBox(ScreenKit.wrapped(message, "error-text"), button);
        box.getStyleClass().addAll("empty-state", "table-state-error");
        table.getProperties().put(STATE_KEY, "error");
        table.setItems(javafx.collections.FXCollections.observableArrayList());
        table.setPlaceholder(box);
    }
}
