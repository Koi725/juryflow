package pt.ua.juryflow.client.dashboard;

import java.util.List;
import java.util.function.Consumer;
import javafx.collections.FXCollections;
import javafx.scene.control.TableView;
import javafx.scene.layout.VBox;
import pt.ua.juryflow.client.common.ui.Screen;
import pt.ua.juryflow.client.common.ui.Tables;
import pt.ua.juryflow.client.workflow.Ui;

/** The "what needs you now" card every dashboard shows first: one row per thing to do, each with a button that opens the screen for it. */
final class NeedsNow {

    static final String TABLE_ID = "needsTable";
    static final String TITLE = "What needs you now";
    static final String NOTHING = "Nothing needs you right now";

    /** One thing to do: what it is, a short detail, the button text and where the button goes. */
    record Item(String what, String detail, String button, Screen screen, Object param) {
    }

    private NeedsNow() {
    }

    /** The card: the items as a sortable table, or {@code whenEmpty} (an empty state saying what to do next). */
    static VBox card(List<Item> items, Consumer<Item> open, VBox whenEmpty) {
        VBox card = Ui.card(TITLE);
        card.getStyleClass().add("card-accent");
        if (items.isEmpty()) {
            card.getChildren().add(whenEmpty);
            return card;
        }
        TableView<Item> table = new TableView<>(FXCollections.observableArrayList(items));
        table.setId(TABLE_ID);
        table.getColumns().add(Tables.sortableColumn("What", 300, Item::what));
        table.getColumns().add(Tables.sortableColumn("Details", 340, Item::detail));
        table.getColumns().add(Ui.<Item>nodeColumn("", 190, item -> Ui.button(item.button(),
                item == items.get(0) ? "button-primary" : "button-ghost", () -> open.accept(item))));
        Ui.fit(table);
        Tables.onOpen(table, open);
        card.getChildren().add(table);
        return card;
    }

    static String firstName(String fullName) {
        return fullName == null || fullName.isBlank() ? "" : fullName.trim().split("\\s+")[0];
    }

    static String plural(long count, String one, String many) {
        return count + " " + (count == 1 ? one : many);
    }
}
