package pt.ua.juryflow.client.auth;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import pt.ua.juryflow.client.auth.model.LoginResponse;
import pt.ua.juryflow.client.common.api.ApiException;
import pt.ua.juryflow.client.common.text.ErrorMessages;
import pt.ua.juryflow.client.common.ui.BaseController;

/** Sign in. A 429 pauses the form with a countdown; a first sign-in goes to the forced password change. */
public class LoginController extends BaseController {

    @FXML
    private TextField username;
    @FXML
    private PasswordField password;
    @FXML
    private Button signInButton;
    @FXML
    private Label notice;
    @FXML
    private Label serverLabel;
    @FXML
    private Hyperlink connectionLink;
    @FXML
    private VBox failureBox;
    @FXML
    private Label failureTitle;
    @FXML
    private Label failureText;

    private Timeline lockout;
    private int secondsLeft;

    @Override
    public void onShow(Object param) {
        String target = app.target() == null ? app.services().api().baseUrl() : app.target();
        serverLabel.setText(target);
        boolean canChange = app.changeConnection() != null;
        connectionLink.setVisible(canChange);
        connectionLink.setManaged(canChange);
        if (param instanceof String text && !text.isBlank()) {
            show(notice, text);
        } else {
            hide(notice);
        }
        username.requestFocus();
    }

    @FXML
    private void onConnectionSettings() {
        if (app.changeConnection() != null) {
            app.changeConnection().run();
        }
    }

    @FXML
    private void onSignIn() {
        if (isBusy() || lockout != null) {
            return;
        }
        String name = username.getText() == null ? "" : username.getText().trim();
        String secret = password.getText() == null ? "" : password.getText();
        if (name.isEmpty() || secret.isEmpty()) {
            fail("Sign in failed", "Enter your username and password.");
            return;
        }
        hide(failureBox);
        signInButton.setText("Signing in...");
        run(() -> app.services().auth().login(name, secret), this::signedIn, this::failed);
    }

    private void signedIn(LoginResponse response) {
        signInButton.setText("Sign in");
        app.session().start(response.user());
        if (response.user().mustChangePassword()) {
            app.navigator().showPasswordChange();
        } else {
            app.navigator().goHome();
        }
    }

    private void failed(ApiException error) {
        signInButton.setText("Sign in");
        password.clear();
        if (error.isTooManyAttempts()) {
            startLockout(error.retryAfterSeconds());
        } else if (error.isUnauthorized()) {
            fail("Sign in failed", "The username or password is not correct.");
        } else {
            fail("Sign in failed", ErrorMessages.friendly(error));
        }
        password.requestFocus();
    }

    /** Disables the form and counts down the seconds from Retry-After. */
    private void startLockout(Integer retryAfter) {
        secondsLeft = retryAfter == null || retryAfter <= 0 ? 30 : retryAfter;
        fail("Too many attempts", ErrorMessages.tooManyAttempts(secondsLeft)
                + " For your security, sign-in is paused for a moment.");
        signInButton.setDisable(true);
        updateCountdown();
        lockout = new Timeline(new KeyFrame(Duration.seconds(1), e -> {
            secondsLeft--;
            if (secondsLeft <= 0) {
                endLockout();
            } else {
                updateCountdown();
            }
        }));
        lockout.setCycleCount(Timeline.INDEFINITE);
        lockout.play();
    }

    private void updateCountdown() {
        signInButton.setText("Try again in " + secondsLeft + "s");
    }

    private void endLockout() {
        lockout.stop();
        lockout = null;
        signInButton.setDisable(false);
        signInButton.setText("Sign in");
        hide(failureBox);
    }

    private void fail(String title, String text) {
        failureTitle.setText(title);
        failureText.setText(text);
        failureBox.setVisible(true);
        failureBox.setManaged(true);
    }

    private static void show(Label label, String text) {
        label.setText(text);
        label.setVisible(true);
        label.setManaged(true);
    }

    private static void hide(javafx.scene.Node node) {
        node.setVisible(false);
        node.setManaged(false);
    }
}
