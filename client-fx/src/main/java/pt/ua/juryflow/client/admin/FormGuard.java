package pt.ua.juryflow.client.admin;

import java.util.function.Supplier;
import javafx.scene.Node;
import javafx.scene.control.ComboBoxBase;
import javafx.scene.control.DatePicker;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.stage.Window;
import pt.ua.juryflow.client.common.ui.Dialogs;

/**
 * Keyboard behaviour of one form: Enter saves, Escape cancels. Cancelling asks first when the person typed
 * something that is not saved; "Leave" resets the form, anything else keeps it as it is.
 */
final class FormGuard {

    private final Supplier<String> state;
    private final Runnable save;
    private final Runnable reset;
    private final Supplier<Window> window;
    private String baseline;

    /** {@code state} describes every field's current value; the form is clean while it equals the baseline. */
    FormGuard(Supplier<String> state, Runnable save, Runnable reset, Supplier<Window> window) {
        this.state = state;
        this.save = save;
        this.reset = reset;
        this.window = window;
        this.baseline = state.get();
    }

    /** One text for all values, to build a {@code state}. */
    static String join(Object... values) {
        StringBuilder text = new StringBuilder();
        for (Object value : values) {
            text.append(value == null ? "" : value).append('\u0001');
        }
        return text.toString();
    }

    /** Makes Enter and Escape in these fields act on the whole form. */
    void install(Node... fields) {
        for (Node field : fields) {
            field.addEventFilter(KeyEvent.KEY_PRESSED, this::onKey);
        }
    }

    /** The form now shows what is saved (or a blank form): nothing is pending. */
    void markClean() {
        baseline = state.get();
    }

    boolean dirty() {
        return !state.get().equals(baseline);
    }

    /** True when nothing would be lost, or the person agreed to lose it. */
    boolean discardOk() {
        return !dirty() || Dialogs.confirmUnsaved(window.get());
    }

    private void onKey(KeyEvent event) {
        if (event.getSource() instanceof ComboBoxBase<?> picker && picker.isShowing()) {
            return;   // Enter and Escape belong to the open list
        }
        if (event.getCode() == KeyCode.ENTER) {
            if (event.getSource() instanceof DatePicker picker) {
                picker.setValue(picker.getConverter().fromString(picker.getEditor().getText()));
            }
            event.consume();
            save.run();
        } else if (event.getCode() == KeyCode.ESCAPE && dirty()) {
            event.consume();
            if (discardOk()) {
                reset.run();
                markClean();
            }
        }
    }
}
