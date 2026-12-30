package pt.ua.juryflow.client.admin;

import java.util.List;
import java.util.Map;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import pt.ua.juryflow.client.admin.model.AdminValidation;
import pt.ua.juryflow.client.admin.model.RegisterProfessorRequest;
import pt.ua.juryflow.client.common.model.Role;
import pt.ua.juryflow.client.common.model.UserResponse;
import pt.ua.juryflow.client.common.ui.BaseController;
import pt.ua.juryflow.client.common.ui.Dialogs;
import pt.ua.juryflow.client.common.ui.ScreenKit;
import pt.ua.juryflow.client.common.ui.SearchBox;
import pt.ua.juryflow.client.common.ui.Tables;

/** Professor accounts: create, grant or revoke the administrator right, deactivate. */
public class ProfessorsAdminController extends BaseController {

    @FXML private TextField fullName;
    @FXML private TextField email;
    @FXML private TextField username;
    @FXML private PasswordField password;
    @FXML private CheckBox adminBox;
    @FXML private Label fullNameError;
    @FXML private Label emailError;
    @FXML private Label usernameError;
    @FXML private Label passwordError;
    @FXML private Button createButton;
    @FXML private TextField search;
    @FXML private TableView<UserResponse> table;

    private static final String EMPTY_TITLE = "No professors yet";
    private static final String EMPTY_BODY = "Create the first professor above.";

    private List<UserResponse> professors = List.of();
    private SearchBox searchBox;
    private FormGuard form;

    @Override
    public void onShow(Object param) {
        ScreenKit.fit(table);
        table.getColumns().setAll(
                Tables.sortableColumn("Name", 200, UserResponse::fullName),
                Tables.sortableColumn("Username", 140, UserResponse::username),
                Tables.sortableColumn("Email", 220, UserResponse::email),
                Tables.sortableColumn("Role", 120, u -> u.admin() ? "Administrator" : "Professor"),
                Tables.sortableColumn("Status", 90, u -> u.active() ? "Active" : "Inactive"),
                actions());
        if (searchBox == null) {
            searchBox = SearchBox.attach(search, q -> load());
            form = new FormGuard(() -> FormGuard.join(fullName.getText(), email.getText(), username.getText(), password.getText(),
                    adminBox.isSelected()), this::onCreate, this::clearForm, this::window);
            form.install(fullName, email, username, password, adminBox);
        }
        ScreenKit.placeholder(table, EMPTY_TITLE, EMPTY_BODY);
        load();
    }

    private TableColumn<UserResponse, String> actions() {
        TableColumn<UserResponse, String> column = new TableColumn<>("Actions");
        column.setPrefWidth(300);
        column.setSortable(false);
        column.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(""));
        column.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                UserResponse user = empty || getIndex() < 0 || getIndex() >= getTableView().getItems().size()
                        ? null : getTableView().getItems().get(getIndex());
                if (user == null) {
                    setGraphic(null);
                    return;
                }
                boolean own = user.id().equals(app.session().user().id());
                Button admin = new Button(user.admin() ? "Revoke admin" : "Grant admin");
                admin.setId("admin-" + user.id());
                admin.getStyleClass().add("button-ghost");
                admin.setDisable(own || !user.active());
                admin.setOnAction(e -> toggleAdmin(user));
                Button active = new Button(user.active() ? "Deactivate" : "Reactivate");
                active.setId("active-" + user.id());
                active.getStyleClass().add("button-ghost");
                active.setDisable(own);
                active.setOnAction(e -> toggleActive(user));
                HBox box = new HBox(6, admin, active);
                box.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
                setGraphic(box);
            }
        });
        return column;
    }

    private void load() {
        String q = searchBox.query();
        load(table, () -> app.services().users().list(Role.PROFESSOR, null, q.isEmpty() ? null : q, 0, 100), page -> {
            if (!searchBox.isCurrent(q)) {
                return;
            }
            professors = page.items();
            searchBox.placeholder(table, q, EMPTY_TITLE, EMPTY_BODY);
            ScreenKit.fill(table, professors);
        }, this::load);
    }

    @FXML
    private void onSearch() {
        searchBox.searchNow();
    }

    @FXML
    private void onCreate() {
        if (isBusy()) {
            return;
        }
        RegisterProfessorRequest request = new RegisterProfessorRequest(text(username), password.getText() == null ? "" : password.getText(),
                text(fullName), text(email), adminBox.isSelected());
        Map<String, String> errors = AdminValidation.validateNewProfessor(request,
                professors.stream().map(UserResponse::username).toList());
        showErrors(errors);
        if (!errors.isEmpty()) {
            return;
        }
        run(() -> app.services().users().createProfessor(request), created -> {
            showSuccess(created.fullName() + " was created. They choose a new password at the first sign-in.");
            clearForm();
            form.markClean();
            load();
        }, error -> {
            showErrors(error.fieldErrors());
            showError(error);
        });
    }

    private void clearForm() {
        fullName.clear();
        email.clear();
        username.clear();
        password.clear();
        adminBox.setSelected(false);
        showErrors(Map.of());
    }

    private void showErrors(Map<String, String> errors) {
        ScreenKit.fieldError(fullNameError, errors.get("fullName"));
        ScreenKit.fieldError(emailError, errors.get("email"));
        ScreenKit.fieldError(usernameError, errors.get("username"));
        ScreenKit.fieldError(passwordError, errors.get("password"));
    }

    private static String text(TextField field) {
        return field.getText() == null ? "" : field.getText().trim();
    }

    private void toggleAdmin(UserResponse user) {
        boolean grant = !user.admin();
        if (isBusy() || !Dialogs.confirm(window(), grant ? "Grant administrator rights?" : "Revoke administrator rights?",
                user.fullName() + (grant ? " will be able to manage editions, users and criteria."
                        : " will no longer be able to manage editions, users and criteria."),
                grant ? "Grant" : "Revoke")) {
            return;
        }
        run(() -> app.services().users().setAdmin(user.id(), grant), updated -> {
            showSuccess(grant ? updated.fullName() + " is now an administrator." : updated.fullName() + " is no longer an administrator.");
            load();
        });
    }

    private void toggleActive(UserResponse user) {
        boolean deactivate = user.active();
        if (isBusy() || deactivate && !Dialogs.confirm(window(), "Deactivate " + user.fullName() + "?",
                "They will not be able to sign in until you reactivate the account.", "Deactivate")) {
            return;
        }
        run(() -> deactivate ? app.services().users().deactivate(user.id()) : app.services().users().reactivate(user.id()), updated -> {
            showSuccess(updated.fullName() + (deactivate ? " was deactivated." : " was reactivated."));
            load();
        });
    }
}
