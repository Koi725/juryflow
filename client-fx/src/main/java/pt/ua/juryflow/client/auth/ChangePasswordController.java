package pt.ua.juryflow.client.auth;

import java.util.Map;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import pt.ua.juryflow.client.auth.model.PasswordRules;
import pt.ua.juryflow.client.common.api.ApiException;
import pt.ua.juryflow.client.common.model.UserResponse;
import pt.ua.juryflow.client.common.ui.BaseController;

/** Password change: forced after the first sign-in (no menu, param TRUE) or from the account menu. */
public class ChangePasswordController extends BaseController {

    @FXML
    private Label title;
    @FXML
    private Label intro;
    @FXML
    private PasswordField currentPassword;
    @FXML
    private PasswordField newPassword;
    @FXML
    private PasswordField confirmation;
    @FXML
    private Label currentPasswordError;
    @FXML
    private Label newPasswordError;
    @FXML
    private Label confirmationError;
    @FXML
    private Button signOutButton;

    private boolean forced;

    @Override
    public void onShow(Object param) {
        forced = Boolean.TRUE.equals(param);
        if (forced) {
            title.setText("Choose a new password");
            intro.setText("Welcome, " + app.session().user().fullName()
                    + ". Your account uses a first password from the administrator. Choose your own before you continue.");
            signOutButton.setVisible(true);
            signOutButton.setManaged(true);
        }
        currentPassword.requestFocus();
    }

    @FXML
    private void onSave() {
        if (isBusy()) {
            return;
        }
        Map<String, String> errors = PasswordRules.validate(
                currentPassword.getText(), newPassword.getText(), confirmation.getText());
        showFieldErrors(errors);
        if (!errors.isEmpty()) {
            return;
        }
        String current = currentPassword.getText();
        String next = newPassword.getText();
        run(() -> app.services().auth().changePassword(current, next), this::changed, this::failed);
    }

    @FXML
    private void onSignOut() {
        run(() -> {
            app.services().auth().logout();
            return null;
        }, ignored -> {
            app.session().end();
            app.navigator().showLogin(null);
        });
    }

    private void changed(UserResponse user) {
        app.session().start(user);
        if (forced) {
            app.navigator().goHome();
        } else {
            currentPassword.clear();
            newPassword.clear();
            confirmation.clear();
            showSuccess("Your password was changed. Your other sessions were signed out.");
        }
    }

    private void failed(ApiException error) {
        if ("BAD_REQUEST".equals(error.code())) {
            showFieldErrors(Map.of("currentPassword", error.getMessage()));
        } else if (!error.fieldErrors().isEmpty()) {
            showFieldErrors(error.fieldErrors());
        } else {
            showError(error);
        }
    }

    private void showFieldErrors(Map<String, String> errors) {
        set(currentPasswordError, errors.get("currentPassword"));
        set(newPasswordError, errors.get("newPassword"));
        set(confirmationError, errors.get("confirmation"));
    }

    private static void set(Label label, String text) {
        label.setText(text == null ? "" : text);
        label.setVisible(text != null);
        label.setManaged(text != null);
    }
}
