package pt.ua.juryflow.client.common.ui;

import java.util.concurrent.Callable;
import java.util.function.Consumer;
import javafx.concurrent.Task;
import javafx.stage.Window;
import pt.ua.juryflow.client.common.AppContext;
import pt.ua.juryflow.client.common.api.ApiException;
import pt.ua.juryflow.client.common.text.ErrorMessages;

/**
 * Base of every FXML controller. Controllers stay thin: they read the form, call a service through
 * {@link #run} and show the result. They never call the ApiClient.
 */
public abstract class BaseController {

    protected AppContext app;
    private ScreenFrame frame;
    /** A success message to show on the next screen that opens (set before navigating away). */
    private static String carriedSuccess;

    /** Called by the ViewLoader before {@link #onShow}. */
    final void attach(AppContext context, ScreenFrame screenFrame) {
        this.app = context;
        this.frame = screenFrame;
        if (carriedSuccess != null && !(this instanceof pt.ua.juryflow.client.shell.ShellController)) {
            String text = carriedSuccess;
            carriedSuccess = null;
            // After onShow, which often clears old messages.
            javafx.application.Platform.runLater(() -> screenFrame.show(MessageKind.SUCCESS, text));
        }
    }

    /** Confirms a step on the screen the person is sent to next, when the current screen closes on success. */
    protected void showSuccessOnNextScreen(String text) {
        carriedSuccess = text;
    }

    /** Called each time the screen opens; {@code param} is what the caller passed to the navigator (often a project id). */
    public void onShow(Object param) {
    }

    /** Runs {@code work} in a background task with the loading overlay; errors show as a friendly banner. */
    protected <T> void run(Callable<T> work, Consumer<T> onSuccess) {
        run(work, onSuccess, error -> showError(error, () -> run(work, onSuccess)));
    }

    /** True when trying the same call again can help: no connection, a server problem or a time-out. */
    public static boolean isRetryable(ApiException error) {
        int status = error.status();
        return error.isNetwork() || status <= 0 || status >= 500 || status == 408;
    }

    protected <T> void run(Callable<T> work, Consumer<T> onSuccess, Consumer<ApiException> onError) {
        Task<T> task = new Task<>() {
            @Override
            protected T call() throws Exception {
                return work.call();
            }
        };
        frame.busy(true);
        task.setOnSucceeded(event -> {
            frame.busy(false);
            onSuccess.accept(task.getValue());
        });
        task.setOnFailed(event -> {
            frame.busy(false);
            ApiException error = asApiException(task.getException());
            // An expired session (401 while signed in) or a forced password change is handled once, by the navigator.
            if (error.isUnauthorized() && app.session().isSignedIn() || error.isPasswordChangeRequired()) {
                return;
            }
            onError.accept(error);
        });
        TaskRunner.submit(task);
    }

    /**
     * Like {@link #run(Callable, Consumer)} for a table's rows: the table shows "Loading…" meanwhile and, on failure,
     * the message with a Retry button that calls {@code retry}.
     */
    protected <T> void load(javafx.scene.control.TableView<?> table, Callable<T> work, Consumer<T> onSuccess, Runnable retry) {
        Tables.showLoading(table);
        run(work, value -> {
            Tables.showLoaded(table);
            onSuccess.accept(value);
        }, error -> {
            Tables.showError(table, ErrorMessages.friendly(error), retry);
            showError(error);
        });
    }

    protected void showError(ApiException error) {
        frame.show(MessageKind.ERROR, ErrorMessages.friendly(error));
    }

    /** The friendly message, with a Retry button that runs {@code retry} when trying again can help. */
    protected void showError(ApiException error, Runnable retry) {
        frame.show(MessageKind.ERROR, ErrorMessages.friendly(error), isRetryable(error) ? retry : null);
    }

    protected void showError(String text) {
        frame.show(MessageKind.ERROR, text);
    }

    protected void showSuccess(String text) {
        frame.show(MessageKind.SUCCESS, text);
    }

    protected void showInfo(String text) {
        frame.show(MessageKind.INFO, text);
    }

    protected void clearMessages() {
        frame.clearMessages();
    }

    protected boolean isBusy() {
        return frame.isBusy();
    }

    protected Window window() {
        return frame.getScene() == null ? null : frame.getScene().getWindow();
    }

    private static ApiException asApiException(Throwable failure) {
        if (failure instanceof ApiException api) {
            return api;
        }
        String message = failure == null || failure.getMessage() == null ? "Something went wrong" : failure.getMessage();
        ApiException wrapped = new ApiException(-1, "CLIENT_ERROR", message, java.util.Map.of(), null);
        wrapped.initCause(failure);
        return wrapped;
    }
}
