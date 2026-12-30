package pt.ua.juryflow.client.auth;

import java.util.function.Consumer;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import pt.ua.juryflow.client.common.api.ConnectionCheck;
import pt.ua.juryflow.client.common.api.ConnectionProbe;
import pt.ua.juryflow.client.common.config.ConfigException;
import pt.ua.juryflow.client.common.config.ConnectionChoice;
import pt.ua.juryflow.client.common.config.ConnectionStore;
import pt.ua.juryflow.client.common.config.ServerAddress;
import pt.ua.juryflow.client.common.ui.Dialogs;
import pt.ua.juryflow.client.common.ui.TaskRunner;

/**
 * The first screen when nothing is chosen yet: "On this computer" or "On a server", a connection test and Save.
 * It runs before any AppContext exists, so it is not a BaseController.
 */
public class ConnectController {

    public static final String VIEW = "/pt/ua/juryflow/client/fxml/auth/connect.fxml";

    /** Asks the user to confirm a warning; true when they agree. Tests replace it. */
    @FunctionalInterface
    interface Confirmer {
        boolean confirm(String title, String text, String confirmLabel);
    }

    @FXML
    private RadioButton localChoice;
    @FXML
    private RadioButton serverChoice;
    @FXML
    private VBox addressBox;
    @FXML
    private TextField address;
    @FXML
    private Label addressError;
    @FXML
    private VBox resultBox;
    @FXML
    private Label result;
    @FXML
    private Button testButton;
    @FXML
    private Button saveButton;

    private ConnectionStore store;
    private ConnectionProbe probe;
    private Consumer<ConnectionChoice> onSaved;
    private Confirmer confirmer = (title, text, label) ->
            Dialogs.confirm(address.getScene() == null ? null : address.getScene().getWindow(), title, text, label);

    /** Wires the view; {@code current} (may be null) is what is shown as the starting choice. */
    public void init(ConnectionStore store, ConnectionProbe probe, ConnectionChoice current,
                     Consumer<ConnectionChoice> onSaved) {
        this.store = store;
        this.probe = probe;
        this.onSaved = onSaved;
        if (current != null && current.serverUrl() != null) {
            serverChoice.setSelected(true);
            address.setText(current.serverUrl());
        }
        localChoice.setOnAction(e -> choiceChanged());
        serverChoice.setOnAction(e -> choiceChanged());
        choiceChanged();
    }

    void setConfirmer(Confirmer confirmer) {
        this.confirmer = confirmer;
    }

    private void choiceChanged() {
        boolean remote = serverChoice.isSelected();
        visible(addressBox, remote);
        testButton.setDisable(!remote);
        visible(resultBox, false);
        visible(addressError, false);
        if (remote) {
            address.requestFocus();
        }
    }

    @FXML
    private void onTest() {
        ServerAddress parsed = parseAddress();
        if (parsed == null) {
            return;
        }
        visible(resultBox, false);
        testButton.setDisable(true);
        testButton.setText("Testing...");
        Task<ConnectionCheck> task = new Task<>() {
            @Override
            protected ConnectionCheck call() {
                return probe.check(parsed.url());
            }
        };
        task.setOnSucceeded(event -> tested(task.getValue()));
        task.setOnFailed(event -> tested(ConnectionCheck.CANNOT_REACH));
        TaskRunner.submit(task);
    }

    private void tested(ConnectionCheck check) {
        testButton.setText("Test connection");
        testButton.setDisable(!serverChoice.isSelected());
        showResult(check.isConnected() ? "alert-success" : "alert-error", check.message());
    }

    @FXML
    private void onSave() {
        ConnectionChoice choice;
        if (serverChoice.isSelected()) {
            ServerAddress parsed = parseAddress();
            if (parsed == null) {
                return;
            }
            if (parsed.needsWarning() && !confirmer.confirm(ConnectionTexts.HTTP_WARNING_TITLE, ServerAddress.WARNING,
                    "Use this address anyway")) {
                return;
            }
            choice = ConnectionChoice.remote(parsed.url());
        } else {
            choice = ConnectionChoice.local();
        }
        try {
            store.save(choice);
        } catch (ConfigException e) {
            showResult("alert-error", e.getMessage());
            return;
        }
        onSaved.accept(choice);
    }

    /** The typed address, or null after showing what is wrong next to the field. */
    private ServerAddress parseAddress() {
        try {
            ServerAddress parsed = ServerAddress.parse(address.getText());
            visible(addressError, false);
            return parsed;
        } catch (ConfigException e) {
            addressError.setText(e.getMessage());
            visible(addressError, true);
            return null;
        }
    }

    private void showResult(String kind, String text) {
        resultBox.getStyleClass().removeAll("alert-success", "alert-error", "alert-warning");
        resultBox.getStyleClass().add(kind);
        result.setText(text);
        visible(resultBox, true);
    }

    private static void visible(Node node, boolean shown) {
        node.setVisible(shown);
        node.setManaged(shown);
    }
}
