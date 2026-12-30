package pt.ua.juryflow.client.common.ui;

import java.util.Optional;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.stage.Window;

/** Confirmation and information dialogs in the app's theme. */
public final class Dialogs {

    private Dialogs() {
    }

    /** Asks before a step that cannot be undone; true when the person confirmed. */
    public static boolean confirm(Window owner, String title, String text, String confirmLabel) {
        ButtonType confirm = new ButtonType(confirmLabel, ButtonBar.ButtonData.OK_DONE);
        ButtonType cancel = new ButtonType("Cancel", ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION, text, confirm, cancel);
        prepare(alert, owner, title);
        Optional<ButtonType> answer = alert.showAndWait();
        return answer.isPresent() && answer.get() == confirm;
    }

    public static final String UNSAVED_TITLE = "Leave without saving?";
    public static final String UNSAVED_TEXT = "You have changes that are not saved. If you leave now, they are lost.";
    public static final String SUBMIT_TITLE = "Submit for good?";
    public static final String SUBMIT_TEXT = "Once submitted, this cannot be changed afterwards. Check it before you continue.";

    /** Asks before leaving a form with unsaved changes; true when the person chose to leave. */
    public static boolean confirmUnsaved(Window owner) {
        return confirm(owner, UNSAVED_TITLE, UNSAVED_TEXT, "Leave");
    }

    /** Asks before a final submit; {@code what} reads like "your grades". True when confirmed. */
    public static boolean confirmSubmit(Window owner, String what) {
        return confirm(owner, SUBMIT_TITLE, submitText(what), "Submit");
    }

    /** The warning of {@link #confirmSubmit}: what is submitted and that it cannot be changed afterwards. */
    public static String submitText(String what) {
        return what == null || what.isBlank() ? SUBMIT_TEXT : "You are about to submit " + what + ". " + SUBMIT_TEXT;
    }

    public static void info(Window owner, String title, String text) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION, text, ButtonType.OK);
        prepare(alert, owner, title);
        alert.showAndWait();
    }

    private static void prepare(Alert alert, Window owner, String title) {
        alert.setTitle(title);
        alert.setHeaderText(title);
        if (owner != null) {
            alert.initOwner(owner);
            if (owner.getScene() != null) {
                alert.getDialogPane().getStylesheets().addAll(owner.getScene().getStylesheets());
            }
        }
        alert.getDialogPane().getStyleClass().add("app-dialog");
    }
}
