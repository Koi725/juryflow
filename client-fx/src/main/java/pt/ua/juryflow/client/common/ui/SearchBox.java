package pt.ua.juryflow.client.common.ui;

import java.util.function.Consumer;
import javafx.animation.PauseTransition;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

/**
 * Search as you type for a list: a short debounce while typing, immediately on Enter, a clear (×) button inside
 * the field, and an empty field always brings back the full list. Also builds the "No results" table placeholder.
 */
public final class SearchBox {

    public static final Duration DEBOUNCE = Duration.millis(250);

    private final TextField field;
    private final Consumer<String> onSearch;
    private final PauseTransition pause = new PauseTransition(DEBOUNCE);
    private final Button clear = new Button("×");

    private SearchBox(TextField field, Consumer<String> onSearch) {
        this.field = field;
        this.onSearch = onSearch;
        pause.setOnFinished(e -> fire());
        clear.setId(field.getId() == null ? "clearSearchButton" : field.getId() + "Clear");
        clear.getStyleClass().add("search-clear");
        clear.setFocusTraversable(false);
        clear.setCursor(Cursor.HAND);
        clear.setAccessibleText("Clear search");
        clear.setOnAction(e -> clear());
        field.getStyleClass().add("search-field");
        updateClear();
        field.textProperty().addListener((obs, old, now) -> {
            updateClear();
            if (query().isEmpty()) {
                searchNow();
            } else {
                pause.playFromStart();
            }
        });
        field.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ESCAPE && !query().isEmpty()) {
                clear();
                e.consume();
            }
        });
        field.setOnAction(e -> searchNow());
        wrap();
    }

    /** Makes {@code field} a search box; {@code onSearch} gets the trimmed query ("" means: show the full list). */
    public static SearchBox attach(TextField field, Consumer<String> onSearch) {
        return new SearchBox(field, onSearch);
    }

    /** The trimmed text of the field, never null. */
    public String query() {
        return field.getText() == null ? "" : field.getText().trim();
    }

    /** True while the field still holds {@code q}: a late answer for an older query can be ignored. */
    public boolean isCurrent(String q) {
        return query().equals(q == null ? "" : q.trim());
    }

    /** Searches right away (Enter, or a Search button). */
    public void searchNow() {
        pause.stop();
        fire();
    }

    /** Empties the field, which reloads the full list. */
    public void clear() {
        if (field.getText() == null || field.getText().isEmpty()) {
            searchNow();
        } else {
            field.clear();
        }
        field.requestFocus();
    }

    /** Placeholder for {@code table}: "No results for 'q'" with a Clear search link, or the normal empty state. */
    public void placeholder(TableView<?> table, String q, String emptyTitle, String emptyBody) {
        String shown = q == null ? "" : q.trim();
        if (shown.isEmpty()) {
            ScreenKit.placeholder(table, emptyTitle, emptyBody);
            return;
        }
        Hyperlink link = new Hyperlink("Clear search");
        link.setId("clearSearch");
        link.setOnAction(e -> clear());
        VBox box = new VBox(ScreenKit.label("No results for '" + shown + "'", "empty-title"),
                ScreenKit.wrapped("Check the spelling or try fewer letters."), link);
        box.getStyleClass().addAll("empty-state", "search-empty");
        table.setPlaceholder(box);
    }

    private void fire() {
        onSearch.accept(query());
    }

    private void updateClear() {
        boolean show = field.getText() != null && !field.getText().isEmpty();
        clear.setVisible(show);
        clear.setManaged(show);
    }

    /** Puts the field and the clear button in one stack, in the field's place, so the × sits inside the field. */
    private void wrap() {
        Parent parent = field.getParent();
        if (!(parent instanceof Pane pane)) {
            return;
        }
        int index = pane.getChildren().indexOf(field);
        StackPane stack = new StackPane();
        stack.getStyleClass().add("search-box");
        stack.setAlignment(Pos.CENTER_RIGHT);
        stack.setMaxWidth(field.getMaxWidth());
        if (field.getPrefWidth() > 0) {
            stack.setPrefWidth(field.getPrefWidth());
        }
        Object hgrow = field.getProperties().get("hbox-hgrow");
        pane.getChildren().remove(index);
        stack.getChildren().addAll(field, clear);
        StackPane.setAlignment(clear, Pos.CENTER_RIGHT);
        pane.getChildren().add(index, stack);
        if (hgrow != null) {
            stack.getProperties().put("hbox-hgrow", hgrow);
        }
        field.setMaxWidth(Double.MAX_VALUE);
    }

    /** The wrapper node (the stack holding the field and its × button). */
    public Node node() {
        return clear.getParent() == null ? field : clear.getParent();
    }
}
