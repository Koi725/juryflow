package pt.ua.juryflow.client.admin;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.layout.VBox;
import pt.ua.juryflow.client.admin.model.LoginAuditResponse;
import pt.ua.juryflow.client.common.model.PageResponse;
import pt.ua.juryflow.client.common.ui.BaseController;
import pt.ua.juryflow.client.common.ui.Formats;
import pt.ua.juryflow.client.common.ui.ScreenKit;

/** Paged table of login attempts (admin). */
public class LoginActivityController extends BaseController {

    private static final int SIZE = 20;

    @FXML private TableView<LoginAuditResponse> table;
    @FXML private VBox emptyBox;
    @FXML private Button previousButton;
    @FXML private Button nextButton;
    @FXML private Label pageLabel;

    private int page;
    private int totalPages = 1;

    @Override
    public void onShow(Object param) {
        ScreenKit.fit(table);
        table.getColumns().setAll(
                ScreenKit.column("When", 180, a -> Formats.dateTime(a.at())),
                ScreenKit.column("Username", 200, LoginAuditResponse::username),
                ScreenKit.column("Result", 120, a -> a.success() ? "Signed in" : "Failed"),
                ScreenKit.column("Reason", 200, a -> a.failureReason() == null ? Formats.EMPTY : reason(a.failureReason())),
                ScreenKit.column("Address", 180, a -> Formats.orDash(a.address())));
        page = 0;
        load();
    }

    private static String reason(String code) {
        return switch (code) {
            case "WRONG_PASSWORD" -> "Wrong password";
            case "UNKNOWN_USER" -> "Unknown user";
            case "INACTIVE_USER" -> "Inactive account";
            case "RATE_LIMITED" -> "Too many attempts";
            default -> code;
        };
    }

    private void load() {
        run(() -> app.services().audit().logins(page, SIZE), this::render);
    }

    private void render(PageResponse<LoginAuditResponse> result) {
        page = result.page();
        totalPages = Math.max(1, result.totalPages());
        table.setItems(FXCollections.observableArrayList(result.items()));
        boolean empty = result.items().isEmpty();
        ScreenKit.setShown(table, !empty);
        emptyBox.getChildren().setAll(empty ? java.util.List.of(ScreenKit.emptyState("No login attempts yet",
                "Attempts appear here as soon as someone signs in or fails to. Rows are kept for the retention period set on the server.")) : java.util.List.of());
        ScreenKit.setShown(emptyBox, empty);
        pageLabel.setText("Page " + (page + 1) + " of " + totalPages + "  ·  " + result.totalElements() + " attempts");
        previousButton.setDisable(page <= 0);
        nextButton.setDisable(page + 1 >= totalPages);
    }

    @FXML
    private void onPrevious() {
        if (page > 0 && !isBusy()) {
            page--;
            load();
        }
    }

    @FXML
    private void onNext() {
        if (page + 1 < totalPages && !isBusy()) {
            page++;
            load();
        }
    }
}
