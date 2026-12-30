package pt.ua.juryflow.client.admin;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextInputControl;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import org.testfx.api.FxRobot;
import org.testfx.util.WaitForAsyncUtils;
import pt.ua.juryflow.client.common.ui.Tables;

/** Reads and sorts table columns by their header text, for the admin screen tests. */
final class AdminTestKit {

    /** "30 Dec 2026, 14:00": day, short month, year, comma, 24-hour time. */
    static final String DATE_PATTERN = "\\d{1,2} [A-Z][a-z]{2} \\d{4}, \\d{2}:\\d{2}";

    private AdminTestKit() {
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static TableColumn<Object, ?> column(TableView<?> table, String title) {
        return (TableColumn) table.getColumns().stream().filter(c -> title.equals(c.getText())).findFirst().orElseThrow();
    }

    /** Sorts like a click on the header (run on the FX thread). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static void sort(TableView<?> table, String title, boolean ascending) {
        Tables.sortBy((TableView) table, column(table, title), ascending);
    }

    /** The shown text of one column, row by row, in the table's current order. */
    static List<String> texts(TableView<?> table, String title) {
        TableColumn<Object, ?> column = column(table, title);
        return IntStream.range(0, table.getItems().size()).mapToObj(i -> String.valueOf(column.getCellData(i))).toList();
    }

    /** Sets the text of a field by its id, without needing the field to be inside the visible window. */
    static void setText(FxRobot robot, String id, String text) {
        robot.interact(() -> ((TextInputControl) robot.lookup(id).query()).setText(text));
    }

    /** Presses a key in a field by its id. Use {@link #pressAndWait} when a dialog may open. */
    static void press(FxRobot robot, String id, KeyCode code) {
        robot.interact(() -> fire(robot, id, code));
    }

    /** Presses a key that opens a dialog: the dialog's own event loop must not block the test thread. */
    static void pressAndWait(FxRobot robot, String id, KeyCode code) {
        Platform.runLater(() -> fire(robot, id, code));
        robot.sleep(300);
        WaitForAsyncUtils.waitForFxEvents();
    }

    private static void fire(FxRobot robot, String id, KeyCode code) {
        Node node = robot.lookup(id).query();
        node.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, false, false, false));
    }

    /** Is a dialog open? */
    static boolean dialogOpen(FxRobot robot) {
        return robot.lookup(".app-dialog").tryQuery().isPresent();
    }

    /** Presses a button of the open dialog by its text, e.g. "Cancel" or "Leave". */
    static void answer(FxRobot robot, String text) {
        Button button = robot.lookup(".app-dialog .button").queryAllAs(Button.class).stream()
                .filter(b -> text.equals(b.getText())).findFirst().orElseThrow();
        Platform.runLater(button::fire);
        robot.sleep(300);
        WaitForAsyncUtils.waitForFxEvents();
    }

    /** The date text the app shows for a UTC instant text such as "2027-01-05T08:00:00Z", in the computer's zone. */
    static String shown(String instant) {
        return DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.UK)
                .format(java.time.Instant.parse(instant).atZone(ZoneId.systemDefault()));
    }
}
